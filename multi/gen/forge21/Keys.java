package ml.forge21;

import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public final class Keys {
    static final Pattern MARK=Pattern.compile("\\$\\([^()\\r\\n]*\\)|\\{\\{[^{}]*}}|\\$?\\{[^{}]*}|%(?:\\d+\\$)?[-+.\\d]*[a-zA-Z%]|§.|<[^<>\\n]+>|\\\\(?:u[\\da-fA-F]{4}|.)|\\r\\n|[\\r\\n\\t]");
    static final Pattern CONTROL=Pattern.compile("[\\x00-\\x08\\x0b\\x0c\\x0e-\\x1f\\u202a-\\u202e\\u2066-\\u2069\\ufffd]");
    static final Pattern CAMEL=Pattern.compile("([a-z])([A-Z])"),WORDS=Pattern.compile("[^a-z]+");
    static final Set<String> SKIP=Set.of("text","name","title","description","desc","label","tooltip","gui","minecraft","plural","singular","extra","lang");
    static final String[][] HINTS={
        {"game control","button controls control keybind hotkey keys key"},
        {"wearable equipment","slot slots accessories accessory curios trinket trinkets equipment armor armour"},
        {"electrical energy","battery electric electricity energy generator voltage charger fuel"},
        {"inventory","inventory container storage chest backpack"},
        {"game settings","setting settings config option options toggle preferences"},
        {"quest","quest quests advancement advancements achievement objective mission"},
        {"magic effect","enchantment enchantments enchant enchants spell magic effect potion"},
        {"terrain","biome dimension terrain worldgen"},{"creature","entity mob creature monster"},
        {"building block","block blocks tile"},{"inventory item","item items tool weapon"},
        {"game interface","gui screen menu widget tooltip label"}};
    static final Map<String,Integer> TYPES=new HashMap<>();
    static { for(int i=0;i<HINTS.length;i++)for(String w:HINTS[i][1].split(" "))TYPES.put(w,i); }
    static Set<String> words(String s){
        var set=new LinkedHashSet<>(Arrays.asList(WORDS.split(CAMEL.matcher(s).replaceAll("$1 $2").toLowerCase(Locale.ROOT))));
        set.remove("");return set;
    }
    static String kind(Set<String> words){
        int index=HINTS.length;
        for(String w:words)index=Math.min(index,TYPES.getOrDefault(w,HINTS.length));
        return index<HINTS.length?HINTS[index][0]:"";
    }
    static String context(String ns,String key,String value){
        String s=value.strip();
        if(s.length()>55||s.split("\\s+").length>5||MARK.matcher(s).find())return "";
        var source=words(s);
        if(source.isEmpty())return "";
        var keys=words(key);var mod=words(ns);keys.removeAll(mod);
        String type=kind(keys);if(type.isEmpty())type=kind(mod);
        keys.removeIf(w->w.length()<3||source.contains(w)||SKIP.contains(w));
        while(keys.size()>3)keys.remove(keys.iterator().next());
        keys.removeAll(Arrays.asList(type.split(" ")));
        return (type+" "+String.join(" ",keys)).trim();
    }
    public static String hash(String ns,String key,String source,String lang){
        String ctx=context(ns,key,source);
        String raw="modlingo/en-es/1/"+(lang.equals("es_es")?"":"mlLang1|"+lang+"|")+(ctx.isEmpty()?"":"mlctx2|"+ctx+"|")+source;
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}
        catch(Exception e){throw new IllegalStateException(e);}
    }
    public static boolean safe(String src,String dst){
        if(dst==null||dst.isBlank()||dst.length()>Math.min(2048,src.length()*4+64)||CONTROL.matcher(dst).find())return false;
        var x=MARK.matcher(src);var y=MARK.matcher(dst);
        while(x.find())if(!y.find()||!x.group().equals(y.group()))return false;
        return !y.find();
    }
}

