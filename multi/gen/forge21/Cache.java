package ml.forge21;

import com.google.gson.*;
import com.google.gson.reflect.TypeToken;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.slf4j.LoggerFactory;

public final class Cache {
    static final String PACK="ModLang-Auto", ID="file/"+PACK;
    record Phrase(String source,String id,String ns){}
    record State(String code,Map<String,Phrase> missing,Map<String,String> local,Map<String,Phrase> all,int applied){}
    static final Set<String> LANGS=Set.of("es_es","es_mx","es_ar","it_it","pt_br","fr_fr","de_de");
    static final Path BASE=Path.of("config","modlang");
    static final Gson GSON=new GsonBuilder().disableHtmlEscaping().create();
    static final org.slf4j.Logger LOG=LoggerFactory.getLogger("ModLang");
    static final AtomicBoolean running=new AtomicBoolean();
    static volatile State current=new State("",Map.of(),Map.of(),Map.of(),0);
    static volatile String status="";
    static final Set<String> started=new HashSet<>();
    static boolean auto(){return Files.exists(BASE.resolve("auto.flag"));}
    static boolean enabled(){return !Files.exists(BASE.resolve("off.flag"));}
    static void flag(String file,boolean on){
        try{Files.createDirectories(BASE);if(on)Files.writeString(BASE.resolve(file),"1");else Files.deleteIfExists(BASE.resolve(file));}
        catch(IOException e){status="No se pudo guardar la configuración";}
    }
    static Map<String,String> read(Path file){
        if(!Files.isRegularFile(file))return Map.of();
        try(var in=Files.newBufferedReader(file)){
            Map<String,String> m=GSON.fromJson(in,new TypeToken<Map<String,String>>(){}.getType());
            if(m!=null){m.values().removeIf(Objects::isNull);return m;}
        }catch(Exception e){LOG.warn("No se pudo leer {}",file);}
        return Map.of();
    }
    static void write(Path file,Map<String,String> values)throws IOException{
        Files.createDirectories(BASE);
        Path tmp=Files.createTempFile(BASE,"cache",".tmp");
        try{
            try(var out=Files.newBufferedWriter(tmp)){GSON.toJson(values,out);}
            try{Files.move(tmp,file,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    static Map<String,String> strings(ResourceManager rm,String ns,String lang){
        Map<String,String> out=new HashMap<>();
        var id=ResourceLocation.fromNamespaceAndPath(ns,"lang/"+lang+".json");
        for(var resource:rm.getResourceStack(id)){
            if(resource.sourcePackId().equals(ID))continue;
            try(var reader=resource.openAsReader()){
                var data=JsonParser.parseReader(reader).getAsJsonObject();
                for(var entry:data.entrySet()){
                    var v=entry.getValue();
                    out.put(entry.getKey(),v.isJsonPrimitive()&&v.getAsJsonPrimitive().isString()?v.getAsString():"");
                }
            }catch(Exception e){LOG.debug("Omitido {}",id);}
        }
        return out;
    }
    public static void prepare(ResourceManager rm,String code,ClientLanguage language){
        current=new State(code,Map.of(),Map.of(),Map.of(),0);
        if(!LANGS.contains(code)||!enabled())return;
        try{
            var cache=read(BASE.resolve(code+".json"));
            var all=new LinkedHashMap<String,Phrase>();
            int applied=0;
            boolean active=rm.getResourceStack(ResourceLocation.fromNamespaceAndPath("modlang","lang/"+code+".json")).stream().anyMatch(r->ID.equals(r.sourcePackId()));
            var pending=new LinkedHashMap<String,Phrase>();
            var localized=new HashSet<String>();
            var terms=new HashMap<String,String>();
            var nativeTerms=strings(rm,"minecraft",code);
            strings(rm,"minecraft","en_us").forEach((k,v)->{
                if(k.startsWith("block.minecraft.")||k.startsWith("item.minecraft.")){
                    var t=nativeTerms.get(k);
                    if(Keys.safe(v,t))terms.merge(v,t,(a,b)->a.equals(b)?a:"");
                }
            });
            vanilla=terms;
            var namespaces=new TreeSet<>(rm.getNamespaces());
            for(String ns:namespaces)localized.addAll(strings(rm,ns,code).keySet());
            for(String ns:namespaces){
                if(Set.of("minecraft","neoforge","modlang","forge").contains(ns))continue;
                for(var entry:strings(rm,ns,"en_us").entrySet()){
                    String k=entry.getKey(),src=entry.getValue();
                    if(localized.contains(k)||src.isBlank()||src.length()>2048)continue;
                    String id=Keys.hash(ns,k,src,code);
                    String t=cache.get(id);
                    all.put(k,new Phrase(src,id,ns));
                    if(Keys.safe(src,t)){if(active&&t.equals(language.getOrDefault(k,"")))applied++;}
                    else pending.put(k,new Phrase(src,id,ns));
                }
            }
            long common=pending.values().stream().filter(p->p.ns.equals("c")).count();
            breakdown="Pendientes · Mods "+(pending.size()-common)+" · Etiquetas comunes "+common;
            current=new State(code,pending,cache,all,applied);
            LOG.info("ModLang {}: {} aplicadas, {} pendientes",code,applied,pending.size());
        }catch(Exception ex){LOG.error("Error al preparar idiomas",ex);}
    }

    static void fail(Exception e){
        LOG.error("Error al aplicar ModLang",e);
        status="Error al aplicar el pack. Revisá latest.log";
        running.set(false);
    }
    static boolean sharing(){return Files.exists(BASE.resolve("donate.flag"));}
    static void select(boolean on,String message,boolean online){
        try{
            var mc=Minecraft.getInstance();
            var repo=mc.getResourcePackRepository();
            repo.reload();
            if(on){
                if(repo.getPack(ID)==null)throw new IOException("Pack no detectado");
                if(!repo.getSelectedIds().contains(ID))repo.addPack(ID);
            }else repo.removePack(ID);
            if(repo.getSelectedIds().contains(ID)!=on)throw new IOException("Selección fallida");
            if(on&&!mc.options.resourcePacks.contains(ID))mc.options.resourcePacks.add(ID);
            if(!on)mc.options.resourcePacks.remove(ID);
            mc.options.save();
            status="Recargando recursos…";
            mc.reloadResourcePacks().whenCompleteAsync((v,error)->{
                if(error!=null){fail(new IOException(error));return;}
                status=on?(repo.getSelectedIds().contains(ID)&&current.applied>0?
                    "Pack activo · "+current.applied+" textos"+message:"Sin textos aplicados. Revisá latest.log"):"Pack desactivado";
                LOG.info("ModLang: {}",status);
                running.set(false);
                if(on&&online&&sharing()&&current.applied>0&&Files.exists(Engine.queue(current.code)))Engine.contribute();
            },mc);
        }catch(Exception ex){fail(ex);}
    }
    static void toggle(){
        if(running.get())return;
        boolean off=enabled();
        flag("off.flag",off);
        if(off){running.set(true);select(false,"",false);}
        else{
            var mc=Minecraft.getInstance();
            mc.getLanguageManager().onResourceManagerReload(mc.getResourceManager());
            start(false,false);
        }
    }
    static volatile Map<String,String> vanilla=Map.of();
    static String breakdown="";
    static void export(){
        var s=current;
        if(s.missing.isEmpty()||!running.compareAndSet(false,true))return;
        Thread.ofPlatform().daemon().start(()->{
            try{
                var groups=new TreeMap<String,Map<String,String>>();
                s.missing.forEach((k,p)->groups.computeIfAbsent(p.ns,n->new TreeMap<>()).put(k,p.source));
                Path dir=BASE.resolve("pendientes");
                Files.createDirectories(dir);
                Path file=dir.resolve("ModLang-"+s.code+".zip");
                try(var out=new java.util.zip.ZipOutputStream(Files.newOutputStream(file))){
                    for(var g:groups.entrySet()){
                        out.putNextEntry(new java.util.zip.ZipEntry("assets/"+g.getKey()+"/lang/en_us.json"));
                        out.write(GSON.toJson(g.getValue()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                        out.closeEntry();
                    }
                }
                StringBuilder report=new StringBuilder();
                groups.forEach((n,m)->report.append(n.equals("c")?"Etiquetas comunes (c)":n).append(" = ").append(m.size()).append("\n"));
                Files.writeString(dir.resolve("resumen-"+s.code+".txt"),report);
                status="Arrastrá "+file.getFileName()+" al traductor";
                net.minecraft.Util.getPlatform().openFile(dir.toFile());
                net.minecraft.Util.getPlatform().openUri(URI.create("https://modlang.qzz.io/app"));
            }catch(Exception e){LOG.warn("Exportación",e);status="Revisá config/modlang/pendientes";}
            finally{running.set(false);}
        });
    }
    static int glossary(State s,Map<String,String> cache)throws IOException{
        if(!s.code.startsWith("es_"))return 0;
        int count=0;
        try(var r=new InputStreamReader(Cache.class.getResourceAsStream("/modlang-es.json"),java.nio.charset.StandardCharsets.UTF_8)){
            var terms=JsonParser.parseReader(r).getAsJsonObject();
            for(var entry:s.missing.entrySet()){
                var p=entry.getValue();
                if(!Keys.safe(p.source,cache.get(p.id))){
                    String name=Furniture.apply(entry.getKey(),p.source);
                    if(name!=null&&Keys.safe(p.source,name)){cache.put(p.id,name);count++;continue;}
                }
                var v=terms.get(entry.getKey());
                if(Keys.safe(p.source,cache.get(p.id))||v==null||!Set.of("c","lazyyyyy","artifacts").contains(p.ns))continue;
                String t=v.getAsString();
                if(Keys.safe(p.source,t)){cache.put(p.id,t);count++;}
            }
        }
        return count;
    }


    static void sync(){start(true,false);}
    static void startup(){start(true,true);}
    static void start(boolean online,boolean automatic){
        var snapshot=current;
        if(!enabled()||!LANGS.contains(snapshot.code)||!running.compareAndSet(false,true))return;
        Path dir=Minecraft.getInstance().getResourcePackDirectory().resolve(PACK);
        status="Preparando Resource Pack…";
        Thread.ofPlatform().daemon().name("ModLang-cache").start(()->{
            var cache=new HashMap<>(snapshot.local);
            var file=BASE.resolve(snapshot.code+".json");
            var keys=new LinkedHashMap<String,String>();

            snapshot.missing.values().forEach(p->{if(!Keys.safe(p.source,cache.get(p.id)))keys.put(p.id,p.source);});
            var ids=new ArrayList<>(keys.keySet());
            int hits=0;
            String result;
            try{
                if(online)hits=Lookup.read(URI.create("https://modlang.qzz.io/api/read"),snapshot,ids,keys,cache);
                result="Recuperadas: "+hits+" / "+ids.size();
            }catch(Exception e){LOG.warn("ModLang: consulta interrumpida",e);result="Consulta interrumpida. Revisa latest.log";}
            int recovered=hits;
            if(current!=snapshot||!enabled()){running.set(false);status="Consulta cancelada";return;}
            int before=cache.size();
            try{
                glossary(snapshot,cache);
                for(var p:snapshot.missing.values()){
                    var t=vanilla.get(p.source);
                    if(!Keys.safe(p.source,cache.get(p.id))&&Keys.safe(p.source,t))cache.put(p.id,t);
                }
                if(cache.size()!=snapshot.local.size()||before!=cache.size())write(file,cache);
                if(online)Engine.translate(snapshot,cache,automatic,file);
                LOG.info("ModLang · caché {} · locales {}",recovered,cache.size()-before);
            }catch(Exception ex){LOG.warn("Motor local",ex);result=online?"Motor incompleto · ver registro":"Error al cargar la caché local";}


            try{
                var values=new TreeMap<String,String>();
                snapshot.all.forEach((k,p)->{
                    var t=cache.get(p.id);
                    if(Keys.safe(p.source,t))values.put(k,t);
                });
                if(values.isEmpty()){
                    status=result.startsWith("Recuperadas")?"Sin coincidencias nuevas":result;
                    running.set(false);return;
                }
                if(Files.exists(dir)&&!Files.isRegularFile(dir.resolve(".modlang-auto")))
                    throw new IOException("Carpeta de pack ya ocupada");
                Files.createDirectories(dir);
                Files.writeString(dir.resolve(".modlang-auto"),"ModLang");
                Path lang=dir.resolve("assets/modlang/lang");
                Files.createDirectories(lang);
                write(lang.resolve(snapshot.code+".json"),values);
                Files.writeString(dir.resolve("pack.mcmeta"),GSON.toJson(Map.of("pack",Map.of(
                    "pack_format",34,"description","ModLang · Traducciones de la comunidad"))));
                String note=result.startsWith("Recuperadas")?"":" · "+result;
                Minecraft.getInstance().execute(()->{
                    if(!current.code.equals(snapshot.code)||!enabled()){running.set(false);status="Consulta cancelada";return;}
                    select(true,note,online);
                });
            }catch(Exception e){fail(e);}
        });
    }
}

