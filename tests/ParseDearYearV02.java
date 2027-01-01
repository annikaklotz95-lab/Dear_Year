import java.nio.file.*;
import java.util.*;
import javax.tools.*;
import com.sun.source.util.JavacTask;
class ParseDearYearV02 {
 public static void main(String[] args) throws Exception {
  JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
  try(StandardJavaFileManager mgr=compiler.getStandardFileManager(null,null,null)){
   List<java.io.File> files=new ArrayList<>();try(var stream=Files.walk(Path.of(args[0]))){stream.filter(p->p.toString().endsWith(".java")).forEach(p->files.add(p.toFile()));}
   DiagnosticCollector<JavaFileObject> dc=new DiagnosticCollector<>();
   JavacTask task=(JavacTask)compiler.getTask(null,mgr,dc,List.of("-source","17","-proc:none"),null,mgr.getJavaFileObjectsFromFiles(files));
   var nodes=task.parse();int count=0;for(var node:nodes){System.out.println("Parsed "+node.getSourceFile().getName());count++;}
   int errors=0;for(var d:dc.getDiagnostics()){if(d.getKind()==Diagnostic.Kind.ERROR){System.out.println(d);errors++;}}
   System.out.println("Parsed "+count+" files; "+errors+" syntax errors.");if(errors>0)System.exit(1);
  }
 }
}
