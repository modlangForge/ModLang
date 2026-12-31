package ml.forge21;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import java.util.concurrent.*;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ml.forge21.Cache.*;

final class Engine {
    static boolean verified(Path p,String checksum)throws Exception{
        if(!Files.isRegularFile(p))return false;
        var md=MessageDigest.getInstance("SHA-256");
        try(var in=Files.newInputStream(p)){in.transferTo(new java.security.DigestOutputStream(OutputStream.nullOutputStream(),md));}
        return HexFormat.of().formatHex(md.digest()).equalsIgnoreCase(checksum);
    }
    static Path model(String lang,boolean online)throws Exception{
        String[] row;
        try(var input=new BufferedReader(new InputStreamReader(Engine.class.getResourceAsStream("/models.txt"),UTF_8))){
            row=input.lines().filter(s->s.startsWith(lang+" ")).findFirst().orElseThrow().split(" ");
        }
        var dir=Files.createDirectories(BASE.resolve("models"));
        var file=dir.resolve(lang+".model").toAbsolutePath();
        if(verified(file,row[2]))return file;
        if(!online)throw new IOException("Falta modelo local");
        status="Descargando modelo EN → "+lang.toUpperCase(Locale.ROOT);
        var tmp=Files.createTempFile(dir,"download",".part");
        try(var client=HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()){
            var req=HttpRequest.newBuilder(URI.create(row[1])).timeout(Duration.ofMinutes(8)).GET().build();
            var response=client.send(req,HttpResponse.BodyHandlers.ofFile(tmp));
            if(response.statusCode()!=200||!verified(tmp,row[2]))throw new IOException("Modelo inválido HTTP "+response.statusCode());
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
            return file;
        }finally{Files.deleteIfExists(tmp);}
    }
    static void unpack(Path root)throws Exception{
        try(var zip=new ZipInputStream(Engine.class.getResourceAsStream("/engine.zip"))){
            ZipEntry e;
            while((e=zip.getNextEntry())!=null){
                Path out=root.resolve(e.getName()).normalize();
                if(!out.startsWith(root))throw new IOException("Ruta inválida");
                if(e.isDirectory())continue;
                Files.createDirectories(out.getParent());
                Files.copy(zip,out);
            }
        }
    }
    static boolean valid(String s,String t){
        if(!Keys.safe(s,t)||t.equalsIgnoreCase(s)||t.contains("\ufffd")||t.contains("<unk>"))return false;
        return s.replaceAll("[^0-9]","").equals(t.replaceAll("[^0-9]",""));
    }
    static Path queue(String lang){return BASE.resolve("aportes-"+lang+".json");}
    static boolean shareable(String s,String t){
        return valid(s,t)&&s.length()<512&&t.length()<800&&!s.matches("(?is).*(https?://|www\\.|@|[\\\\/]|\\d{7}|token|password|secret|api.key).*")
             &&!t.matches("(?is).*(https?://|www\\.|@|[\\\\/]|\\d{7}).*");
    }
    static void translate(State state,Map<String,String> cache,boolean automatic,Path file)throws Exception{
        Path memo=BASE.resolve("omitidos-v1-"+state.code()+".json");
        var skip=new HashMap<>(read(memo));
        var todo=new LinkedHashMap<String,String>();
        state.missing().values().forEach(p->{
            if(!(automatic&&skip.containsKey(p.id()))&&!Keys.safe(p.source(),cache.get(p.id()))&&p.source().matches("(?s).*[a-zA-Z].*"))todo.put(p.id(),p.source());
        });
        if(todo.isEmpty())return;
        if(!System.getProperty("os.name").startsWith("Windows")||!System.getProperty("os.arch").equals("amd64"))throw new IOException("Requiere Windows x64");
        var data=model(state.code().substring(0,2),true);
        var root=Files.createTempDirectory("ModLang-");
        var proposed=new HashMap<>(read(queue(state.code())));
        Process proc=null;
        try{
            status="Iniciando traductor local…";
            unpack(root);
            var pb=new ProcessBuilder(root.resolve("python.exe").toString(),"-I","-B","-W","ignore","translate.py",data.toString());
            pb.directory(root.toFile()).redirectError(ProcessBuilder.Redirect.appendTo(BASE.resolve("motor.log").toAbsolutePath().toFile()));
            proc=pb.start();
            var child=proc;
            var same=new LinkedHashMap<String,List<String>>();
            todo.forEach((id,text)->same.computeIfAbsent(text,k->new ArrayList<>()).add(id));
            var ids=new ArrayList<String>();same.values().forEach(group->ids.add(group.get(0)));
            try(var timeout=Executors.newSingleThreadScheduledExecutor();var in=child.inputReader(UTF_8);var out=child.outputWriter(UTF_8)){
                for(int i=0;i<ids.size()&&current==state&&enabled();i+=32){
                    var batch=ids.subList(i,Math.min(ids.size(),i+32));
                    status="Traduciendo en tu PC · "+i+" / "+ids.size();
                    out.write(GSON.toJson(batch.stream().map(todo::get).toList()));out.newLine();out.flush();
                    var alarm=timeout.schedule(child::destroyForcibly,180,TimeUnit.SECONDS);
                    String line;
                    try{line=in.readLine();}
                    finally{alarm.cancel(false);}
                    if(line==null)throw new IOException("Motor detenido. Revisá motor.log");
                    var arr=GSON.fromJson(line,String[].class);
                    if(arr.length!=batch.size())throw new IOException("Respuesta incompleta");
                    for(int j=0;j<arr.length;j++){
                        String id=batch.get(j),s=todo.get(id),t=arr[j];
                        for(String hash:same.get(s)){
                            if(!valid(s,t)){skip.put(hash,"1");continue;}
                            skip.remove(hash);
                            cache.put(hash,t);
                            if(shareable(s,t))proposed.put(hash,t);
                        }
                    }
                    if(i%1024==992){write(file,cache);write(queue(state.code()),proposed);}
                }
            }
        }finally{
            if(proc!=null){proc.destroyForcibly();proc.waitFor(5,TimeUnit.SECONDS);}
            try(var paths=Files.walk(root)){for(var path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}
            catch(IOException e){LOG.warn("No se pudo limpiar el motor temporal",e);}
            write(file,cache);write(queue(state.code()),proposed);write(memo,skip);
        }
    }

    static void contribute(){
        var state=current;
        if(!running.compareAndSet(false,true))return;
        Thread.ofPlatform().daemon().start(()->{
            int saved=0;
            try(var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()){
                var file=queue(state.code());
                var pending=new HashMap<>(read(file));
                var rows=new LinkedHashMap<String,String>();
                for(var p:state.all().values()){
                    var t=pending.get(p.id());
                    if(t!=null&&t.equals(state.local().get(p.id()))&&shareable(p.source(),t))rows.put(p.id(),t);
                }
                var ids=new ArrayList<>(rows.keySet());
                if(ids.isEmpty()){if(!status.startsWith("Pack activo"))status="Sin aportes nuevos";return;}
                try(var pool=Executors.newFixedThreadPool(2)){
                    int pos=0,done=0;
                    while(pos<ids.size()){
                        var jobs=new LinkedHashMap<List<String>,Future<Integer>>();
                        for(int lane=0;lane<2&&pos<ids.size();lane++){
                            int start=pos;
                            var body=new ByteArrayOutputStream();
                            body.write('[');
                            while(pos<ids.size()&&pos-start<500){
                                var id=ids.get(pos);
                                byte[] row=GSON.toJson(List.of(id,rows.get(id))).getBytes(UTF_8);
                                if(body.size()+row.length+2>510000)break;
                                if(pos!=start)body.write(',');
                                body.writeBytes(row);pos++;
                            }
                            body.write(']');
                            var batch=ids.subList(start,pos);
                            jobs.put(batch,pool.submit(()->{
                                var req=HttpRequest.newBuilder(URI.create("https://modlang.qzz.io/api/write"))
                                    .timeout(Duration.ofSeconds(25)).header("Content-Type","application/json")
                                    .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
                                var res=client.send(req,HttpResponse.BodyHandlers.ofString());
                                if(res.statusCode()!=200)throw new IOException("HTTP "+res.statusCode());
                                int count=JsonParser.parseString(res.body()).getAsJsonObject().get("saved").getAsInt();
                                if(count<0||count>batch.size())throw new IOException("Respuesta inválida");
                                return count;
                            }));
                        }
                        Exception failure=null;
                        for(var job:jobs.entrySet()){
                            status="Compartiendo · "+done+" / "+ids.size();
                            try{
                                saved+=job.getValue().get();
                                job.getKey().forEach(pending::remove);
                                done+=job.getKey().size();
                            }catch(ExecutionException e){failure=e;}
                        }
                        if(pending.isEmpty())Files.deleteIfExists(file);else write(file,pending);
                        if(failure!=null)throw failure;
                    }
                }

                status="Aportes nuevos: "+saved+" de "+ids.size();
            }catch(Exception e){LOG.warn("Error de aporte",e);status="Envío incompleto. Podés reintentar";}
            finally{running.set(false);}
        });
    }
}
