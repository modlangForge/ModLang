package ml.forge20;
import java.util.*;
import java.util.regex.*;
import java.io.*;
import com.google.gson.*;
final class Furniture {
    static final Pattern form=Pattern.compile("^(Light Blue|Light Gr[ae]y|White|Black|Red|Yellow|Green|Blue|Gr[ae]y|Purple|Pink|Orange|Magenta|Cyan|Lime|Brown) ([A-Za-z]+(?: [A-Za-z]+){0,3}?) (?:(Raised|Small|Tall|Fancy|Flat) )?(Seat Back|Seat|Display Case)$");
    static final JsonObject terms;
    static{
        try(var r=new InputStreamReader(Furniture.class.getResourceAsStream("/woods.json"),java.nio.charset.StandardCharsets.UTF_8)){
            terms=JsonParser.parseReader(r).getAsJsonObject();
        }catch(IOException ex){throw new UncheckedIOException(ex);}
    }
    static String apply(String key,String text){
        if(!(key.startsWith("item.bibliocraft.")||key.startsWith("block.bibliocraft."))||text.length()>90)return null;
        var m=form.matcher(text);
        if(!m.matches()||m.group(3)!=null&&!m.group(4).equals("Seat Back"))return null;
        String wood=m.group(2).toLowerCase(Locale.ROOT);
        var woods=terms.getAsJsonObject("woods");
        var dye=terms.getAsJsonObject("colors").get(m.group(1).toLowerCase(Locale.ROOT));
        if(dye==null)return null;
        String style=switch(Objects.toString(m.group(3),"")){
            case "Small"->" pequeño";case "Tall"->" alto";case "Fancy"->" elegante";
            case "Flat"->" plano";case "Raised"->" elevado";default->"";};
        String noun=switch(m.group(4)){
            case "Seat"->"Asiento";case "Display Case"->"Vitrina";default->"Respaldo"+style+" de asiento";};
        return noun+" de "+(woods.has(wood)?woods.get(wood).getAsString():m.group(2))+" de color "+dye.getAsString();
    }
}
