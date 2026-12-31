import net.fabricmc.mappingio.*;
import net.fabricmc.mappingio.tree.*;
import java.nio.file.*;
import java.util.*;
class Maps{
 public static void main(String[] args)throws Exception{
 var pg=new MemoryMappingTree();MappingReader.read(Path.of(args[0]+".txt"),pg);
 var it=new MemoryMappingTree(); MappingReader.read(Path.of(args[1]),it);
 var forge=args[2].startsWith("forge");
 var o=new StringBuilder("tiny\t2\t0\tnamed\tout\n");
 for(var c:pg.getClasses()){
  var d=it.getClass(c.getDstName(0));if(d==null)continue;
  o.append("c\t"+c.getSrcName()+"\t"+(forge?c.getSrcName():d.getDstName(0))+"\n");
  for(var m:c.getMethods()){
   var t=d.getMethod(m.getDstName(0),m.getDstDesc(0));if(t==null)continue;
   if(m.getSrcName().equals("loadFrom")&&c.getSrcName().endsWith("/ClientLanguage")||m.getSrcName().equals("init")&&c.getSrcName().endsWith("/TitleScreen"))System.out.println(c.getSrcName()+" "+m.getSrcName()+" "+t.getDstName(0));
   o.append("\tm\t"+m.getSrcDesc()+"\t"+m.getSrcName()+"\t"+t.getDstName(0)+"\n");
  }
  for(var m:c.getFields()){
   var t=d.getField(m.getDstName(0),null);if(t==null)continue;
   o.append("\tf\t"+m.getSrcDesc()+"\t"+m.getSrcName()+"\t"+t.getDstName(0)+"\n");
  }
 }
 Files.writeString(Path.of(args[2]+".tiny"),o);
 }
}
