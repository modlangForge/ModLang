package ml.forge21;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.GZIPInputStream;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import static ml.forge21.Cache.*;

final class Lookup {
    record Reply(List<String> ids,String[] values){}
    static Reply fetch(HttpClient client,URI endpoint,List<String> batch)throws Exception{
        var request=HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(20))
            .header("Content-Type","application/json").header("Accept-Encoding","gzip")
            .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(batch))).build();
        var res=client.send(request,HttpResponse.BodyHandlers.ofByteArray());
        if(res.statusCode()!=200)throw new IOException("HTTP "+res.statusCode());
        var body=new ByteArrayInputStream(res.body());
        boolean gzip=res.headers().firstValue("Content-Encoding").orElse("").equalsIgnoreCase("gzip");
        try(InputStream in=gzip?new GZIPInputStream(body):body){
            var bytes=in.readNBytes(16777217);
            if(bytes.length>16777216)throw new IOException("Respuesta excesiva");
            var values=GSON.fromJson(new String(bytes,StandardCharsets.UTF_8),String[].class);
            if(values==null||values.length!=batch.size())throw new IOException("Respuesta incompleta");
            return new Reply(batch,values);
        }
    }
    static int read(URI endpoint,State snapshot,List<String> ids,Map<String,String> keys,Map<String,String> cache)throws Exception{
        if(ids.isEmpty())return 0;
        int hits=0,done=0,next=0,active=0;
        long start=System.nanoTime();
        status="Consultando 0 / "+ids.size();
        try(var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
            var pool=Executors.newFixedThreadPool(3)){
            var queue=new ExecutorCompletionService<Reply>(pool);
            while(done<ids.size()&&current==snapshot&&enabled()){
                while(active<3&&next<ids.size()){
                    var batch=ids.subList(next,Math.min(next+1500,ids.size()));
                    next+=batch.size();active++;
                    queue.submit(()->fetch(client,endpoint,batch));
                }
                var reply=queue.take().get();active--;
                for(int i=0;i<reply.ids.size();i++){
                    var id=reply.ids.get(i);var t=reply.values[i];
                    if(Keys.safe(keys.get(id),t)){cache.put(id,t);hits++;}
                }
                done+=reply.ids.size();
                status="Consultados "+done+" / "+ids.size()+" · "+hits+" encontrados";
            }
        }
        LOG.info("ModLang: caché {} de {} en {} ms",hits,done,(System.nanoTime()-start)/1000000);
        return hits;
    }
}
