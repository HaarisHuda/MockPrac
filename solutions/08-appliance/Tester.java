import java.lang.reflect.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import javax.tools.*;
import com.sun.source.tree.*;
import com.sun.source.util.*;

/** Supplied judge. Run: javac *.java && java Tester [samples|all] [report-file] */
public class Tester {
    interface Check { void run() throws Exception; }
    static class Mismatch extends Exception {}
    static class Missing extends Exception {}
    static class Case {
        String id, category, name, expected; boolean sample; Check check;
        Case(String i,String c,String n,String e,boolean s,Check k){id=i;category=c;name=n;expected=e;sample=s;check=k;}
    }
    static List<Case> tests = new ArrayList<>();
    static ThreadLocal<URLClassLoader> loaders = new ThreadLocal<>();
    static void add(String id,String cat,String name,String expected,boolean sample,Check check){tests.add(new Case(id,cat,name,expected,sample,check));}
    static Class<?> type(String name) throws Exception {
        try { return Class.forName(name,false,loaders.get()); } catch(ClassNotFoundException e){throw new Missing();}
    }
    static boolean compatible(Class<?> t,Object v){
        if(v==null)return !t.isPrimitive();
        if(!t.isPrimitive())return t.isInstance(v);
        return (t==int.class&&v instanceof Integer)||(t==float.class&&v instanceof Float)||(t==double.class&&v instanceof Double)||(t==boolean.class&&v instanceof Boolean)||(t==char.class&&v instanceof Character)||(t==long.class&&v instanceof Long);
    }
    static boolean argsMatch(Class<?>[] types,Object[] args){
        if(types.length!=args.length)return false;
        for(int i=0;i<types.length;i++)if(!compatible(types[i],args[i]))return false;
        return true;
    }
    static Object o(String name,Object... args)throws Exception {
        for(Constructor<?> k:type(name).getDeclaredConstructors())if(argsMatch(k.getParameterTypes(),args)){k.setAccessible(true);return k.newInstance(args);}
        throw new Missing();
    }
    static Object c(Object obj,String method,Object... args)throws Exception {
        for(Class<?> k=obj.getClass();k!=null;k=k.getSuperclass())for(Method m:k.getDeclaredMethods())if(m.getName().equals(method)&&argsMatch(m.getParameterTypes(),args)){m.setAccessible(true);return m.invoke(obj,args);}
        throw new Missing();
    }
    static Object s(String name,String method,Object... args)throws Exception {
        for(Method m:type(name).getDeclaredMethods())if(m.getName().equals(method)&&argsMatch(m.getParameterTypes(),args)){m.setAccessible(true);return m.invoke(null,args);}
        throw new Missing();
    }
    static Field fld(Class<?> cls,String name)throws Exception {
        for(Class<?> k=cls;k!=null;k=k.getSuperclass())try {Field f=k.getDeclaredField(name);f.setAccessible(true);return f;}catch(NoSuchFieldException ignored){}
        throw new Missing();
    }
    static Object f(Object obj,String name)throws Exception{return fld(obj.getClass(),name).get(obj);}
    static Object sf(String cls,String name)throws Exception{return fld(type(cls),name).get(null);}
    static void set(Object obj,String name,Object value)throws Exception{fld(obj.getClass(),name).set(obj,value);}
    static void eq(Object expected,Object actual)throws Exception {
        if(expected instanceof Number && actual instanceof Number){
            double a=((Number)actual).doubleValue(),e=((Number)expected).doubleValue();
            if(!Double.isFinite(a)||Math.abs(a-e)>0.001)throw new Mismatch();
        }else if(!Objects.deepEquals(expected,actual))throw new Mismatch();
    }
    static void same(Object a,Object b)throws Exception{if(a!=b)throw new Mismatch();}
    static String signature(Class<?>[] ts){StringJoiner j=new StringJoiner(",");for(Class<?> t:ts)j.add(t.getTypeName());return j.toString();}
    static void fieldCheck(String cls,String name,String typ,int modifiers)throws Exception{
        Field x;try{x=type(cls).getDeclaredField(name);}catch(NoSuchFieldException e){throw new Mismatch();}
        eq(typ,x.getType().getTypeName());eq(modifiers,x.getModifiers());
    }
    static void methodCheck(String cls,String name,String ret,String params,int modifiers)throws Exception{
        for(Method m:type(cls).getDeclaredMethods())if(m.getName().equals(name)&&signature(m.getParameterTypes()).equals(params)){eq(ret,m.getReturnType().getTypeName());eq(modifiers,m.getModifiers());return;}
        throw new Mismatch();
    }
    static void constructorCheck(String cls,String params)throws Exception{
        for(Constructor<?> k:type(cls).getDeclaredConstructors())if(signature(k.getParameterTypes()).equals(params)){eq(Modifier.PUBLIC,k.getModifiers());return;}
        throw new Mismatch();
    }
    static void exactMembers(String cls,int fields,int methods,int constructors)throws Exception{
        Class<?> t=type(cls);eq(fields,(int)Arrays.stream(t.getDeclaredFields()).filter(x->!x.isSynthetic()).count());
        eq(methods,(int)Arrays.stream(t.getDeclaredMethods()).filter(x->!x.isSynthetic()).count());eq(constructors,t.getDeclaredConstructors().length);
    }
    static void callsCheck(String cls,String method,String required)throws Exception {
        JavaCompiler compiler=ToolProvider.getSystemJavaCompiler();
        try(StandardJavaFileManager fm=compiler.getStandardFileManager(null,null,null)){
            JavacTask task=(JavacTask)compiler.getTask(null,fm,d->{},List.of("-proc:none"),null,fm.getJavaFileObjects(cls+".java"));
            boolean[] found={false};
            for(CompilationUnitTree unit:task.parse())new TreeScanner<Void,Void>(){
                public Void visitMethod(MethodTree node,Void p){
                    if(node.getName().contentEquals(method))new TreeScanner<Void,Void>(){
                        public Void visitMethodInvocation(MethodInvocationTree n,Void v){if(n.getMethodSelect().toString().equals(required))found[0]=true;return super.visitMethodInvocation(n,v);}
                    }.scan(node.getBody(),null);return null;
                }
            }.scan(unit,null);
            eq(true,found[0]);
        }
    }
    static String quoted(String s){return "\""+s.replace("\\","\\\\").replace("\"","\\\"").replace("\n","\\n").replace("\r","\\r").replace("\t","\\t")+"\"";}
    static void register(){
        add("S001","structural","ServiceBooking superclass","ServiceBooking extends java.lang.Object",true, () -> { eq("java.lang.Object",type("ServiceBooking").getSuperclass().getName()); });
        add("S002","structural","ServiceBooking visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("ServiceBooking").getModifiers()); });
        add("S003","structural","ServiceBooking.appliance","private Appliance appliance",false, () -> { fieldCheck("ServiceBooking","appliance","Appliance",2); });
        add("S004","structural","ServiceBooking.serviceType","private char serviceType",false, () -> { fieldCheck("ServiceBooking","serviceType","char",2); });
        add("S005","structural","ServiceBooking constructor","public ServiceBooking(Appliance appliance, char serviceType)",false, () -> { constructorCheck("ServiceBooking","Appliance,char"); });
        add("S006","structural","ServiceBooking.getAppliance signature","public Appliance getAppliance()",false, () -> { methodCheck("ServiceBooking","getAppliance","Appliance","",1); });
        add("S007","structural","ServiceBooking.identifyLabourCharge signature","public int identifyLabourCharge()",false, () -> { methodCheck("ServiceBooking","identifyLabourCharge","int","",1); });
        add("S008","structural","ServiceBooking.calculateServiceAmount signature","public double calculateServiceAmount()",false, () -> { methodCheck("ServiceBooking","calculateServiceAmount","double","",1); });
        add("S009","structural","ServiceBooking exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("ServiceBooking",2,3,1); });
        add("S010","structural","Appliance superclass","Appliance extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Appliance").getSuperclass().getName()); });
        add("S011","structural","Appliance visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Appliance").getModifiers()); });
        add("S012","structural","Appliance.serialNumber","private String serialNumber",false, () -> { fieldCheck("Appliance","serialNumber","java.lang.String",2); });
        add("S013","structural","Appliance.ageMonths","private int ageMonths",false, () -> { fieldCheck("Appliance","ageMonths","int",2); });
        add("S014","structural","Appliance constructor","public Appliance(String serialNumber, int ageMonths)",false, () -> { constructorCheck("Appliance","java.lang.String,int"); });
        add("S015","structural","Appliance.getSerialNumber signature","public String getSerialNumber()",false, () -> { methodCheck("Appliance","getSerialNumber","java.lang.String","",1); });
        add("S016","structural","Appliance.isUnderWarranty signature","public boolean isUnderWarranty()",false, () -> { methodCheck("Appliance","isUnderWarranty","boolean","",1); });
        add("S017","structural","Appliance exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Appliance",2,2,1); });
        add("S018","structural","RepairBooking superclass","RepairBooking extends ServiceBooking",true, () -> { eq("ServiceBooking",type("RepairBooking").getSuperclass().getName()); });
        add("S019","structural","RepairBooking visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("RepairBooking").getModifiers()); });
        add("S020","structural","RepairBooking.partName","private String partName",false, () -> { fieldCheck("RepairBooking","partName","java.lang.String",2); });
        add("S021","structural","RepairBooking.quantity","private int quantity",false, () -> { fieldCheck("RepairBooking","quantity","int",2); });
        add("S022","structural","RepairBooking.serviceId","private String serviceId",false, () -> { fieldCheck("RepairBooking","serviceId","java.lang.String",2); });
        add("S023","structural","RepairBooking.counter","private static int counter",false, () -> { fieldCheck("RepairBooking","counter","int",10); });
        add("S024","structural","RepairBooking constructor","public RepairBooking(Appliance appliance, char serviceType, String partName, int quantity)",false, () -> { constructorCheck("RepairBooking","Appliance,char,java.lang.String,int"); });
        add("S025","structural","RepairBooking.getServiceId signature","public String getServiceId()",false, () -> { methodCheck("RepairBooking","getServiceId","java.lang.String","",1); });
        add("S026","structural","RepairBooking.checkPartAvailability signature","public int checkPartAvailability()",false, () -> { methodCheck("RepairBooking","checkPartAvailability","int","",1); });
        add("S027","structural","RepairBooking.generateServiceId signature","public String generateServiceId()",false, () -> { methodCheck("RepairBooking","generateServiceId","java.lang.String","",1); });
        add("S028","structural","RepairBooking.calculateServiceAmount signature","public double calculateServiceAmount()",false, () -> { methodCheck("RepairBooking","calculateServiceAmount","double","",1); });
        add("S029","structural","RepairBooking exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("RepairBooking",4,4,1); });
        add("S030","structural","PartsCatalog superclass","PartsCatalog extends java.lang.Object",true, () -> { eq("java.lang.Object",type("PartsCatalog").getSuperclass().getName()); });
        add("S031","structural","PartsCatalog visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("PartsCatalog").getModifiers()); });
        add("S032","structural","PartsCatalog.names","public static String[] names",false, () -> { fieldCheck("PartsCatalog","names","java.lang.String[]",9); });
        add("S033","structural","PartsCatalog.prices","public static float[] prices",false, () -> { fieldCheck("PartsCatalog","prices","float[]",9); });
        add("S034","structural","PartsCatalog.stock","public static int[] stock",false, () -> { fieldCheck("PartsCatalog","stock","int[]",9); });
        add("S035","structural","PartsCatalog constructor","public PartsCatalog()",false, () -> { constructorCheck("PartsCatalog",""); });
        add("S036","structural","PartsCatalog.findPartIndex signature","public static int findPartIndex(String partName)",false, () -> { methodCheck("PartsCatalog","findPartIndex","int","java.lang.String",9); });
        add("S037","structural","PartsCatalog exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("PartsCatalog",3,1,1); });
        add("F001","functional","isUnderWarranty: -1 months","false",false, () -> { eq(false,c(o("Appliance","A1",-1),"isUnderWarranty")); });
        add("F002","functional","isUnderWarranty: 0 months","true",false, () -> { eq(true,c(o("Appliance","A1",0),"isUnderWarranty")); });
        add("F003","functional","isUnderWarranty: 1 months","true",false, () -> { eq(true,c(o("Appliance","A1",1),"isUnderWarranty")); });
        add("F004","functional","isUnderWarranty: 12 months","true",true, () -> { eq(true,c(o("Appliance","A1",12),"isUnderWarranty")); });
        add("F005","functional","isUnderWarranty: 13 months","false",false, () -> { eq(false,c(o("Appliance","A1",13),"isUnderWarranty")); });
        add("F006","functional","isUnderWarranty: 50 months","false",false, () -> { eq(false,c(o("Appliance","A1",50),"isUnderWarranty")); });
        add("F007","functional","findPartIndex: Filter","0",false, () -> { eq(0,s("PartsCatalog","findPartIndex",(Object)"Filter")); });
        add("F008","functional","findPartIndex: filter","0",false, () -> { eq(0,s("PartsCatalog","findPartIndex",(Object)"filter")); });
        add("F009","functional","findPartIndex: MOTOR","1",false, () -> { eq(1,s("PartsCatalog","findPartIndex",(Object)"MOTOR")); });
        add("F010","functional","findPartIndex: Sensor","2",false, () -> { eq(2,s("PartsCatalog","findPartIndex",(Object)"Sensor")); });
        add("F011","functional","findPartIndex: Cable","-1",false, () -> { eq(-1,s("PartsCatalog","findPartIndex",(Object)"Cable")); });
        add("F012","functional","findPartIndex: None","-1",false, () -> { eq(-1,s("PartsCatalog","findPartIndex",(Object)null)); });
        add("F013","functional","checkPartAvailability: Filter, 1","0; stock unchanged",false, () -> { eq(0,c(o("RepairBooking",o("Appliance","A1",1),'R',"Filter",1),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F014","functional","checkPartAvailability: Filter, 3","0; stock unchanged",false, () -> { eq(0,c(o("RepairBooking",o("Appliance","A1",1),'R',"Filter",3),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F015","functional","checkPartAvailability: Motor, 2","1; stock unchanged",true, () -> { eq(1,c(o("RepairBooking",o("Appliance","A1",1),'R',"Motor",2),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F016","functional","checkPartAvailability: Motor, 3","-1; stock unchanged",false, () -> { eq(-1,c(o("RepairBooking",o("Appliance","A1",1),'R',"Motor",3),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F017","functional","checkPartAvailability: Sensor, 0","-1; stock unchanged",false, () -> { eq(-1,c(o("RepairBooking",o("Appliance","A1",1),'R',"Sensor",0),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F018","functional","checkPartAvailability: Sensor, 4","-1; stock unchanged",false, () -> { eq(-1,c(o("RepairBooking",o("Appliance","A1",1),'R',"Sensor",4),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F019","functional","checkPartAvailability: Cable, 1","-1; stock unchanged",false, () -> { eq(-1,c(o("RepairBooking",o("Appliance","A1",1),'R',"Cable",1),"checkPartAvailability"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F020","functional","Service: age 12, type R, Filter, 2","amount = 500.0; ID = SV900; stock = [3, 2, 4]",true, () -> { Object x=o("RepairBooking",o("Appliance","A1",12),'R',"Filter",2);eq(500.0,c(x,"calculateServiceAmount"));eq("SV900",c(x,"getServiceId"));eq(new int[]{3,2,4},sf("PartsCatalog","stock")); });
        add("F021","functional","Service: age 13, type E, Motor, 1","amount = 2700.0; ID = SV900; stock = [5, 1, 4]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",13),'E',"Motor",1);eq(2700.0,c(x,"calculateServiceAmount"));eq("SV900",c(x,"getServiceId"));eq(new int[]{5,1,4},sf("PartsCatalog","stock")); });
        add("F022","functional","Service: age 0, type e, Sensor, 3","amount = 1200.0; ID = SV900; stock = [5, 2, 1]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",0),'e',"Sensor",3);eq(1200.0,c(x,"calculateServiceAmount"));eq("SV900",c(x,"getServiceId"));eq(new int[]{5,2,1},sf("PartsCatalog","stock")); });
        add("F023","functional","Service: age -1, type R, Filter, 1","amount = 900.0; ID = SV900; stock = [4, 2, 4]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",-1),'R',"Filter",1);eq(900.0,c(x,"calculateServiceAmount"));eq("SV900",c(x,"getServiceId"));eq(new int[]{4,2,4},sf("PartsCatalog","stock")); });
        add("F024","functional","Service: age 12, type X, Filter, 1","amount = -1.0; ID = NA; stock = [5, 2, 4]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",12),'X',"Filter",1);eq(-1.0,c(x,"calculateServiceAmount"));eq("NA",c(x,"getServiceId"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F025","functional","Service: age 12, type R, Motor, 3","amount = -1.0; ID = NA; stock = [5, 2, 4]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",12),'R',"Motor",3);eq(-1.0,c(x,"calculateServiceAmount"));eq("NA",c(x,"getServiceId"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F026","functional","Service: age 12, type R, Cable, 1","amount = -1.0; ID = NA; stock = [5, 2, 4]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",12),'R',"Cable",1);eq(-1.0,c(x,"calculateServiceAmount"));eq("NA",c(x,"getServiceId"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F027","functional","Service: age 12, type R, Filter, 0","amount = -1.0; ID = NA; stock = [5, 2, 4]",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",12),'R',"Filter",0);eq(-1.0,c(x,"calculateServiceAmount"));eq("NA",c(x,"getServiceId"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F028","functional","Null appliance","amount = -1.0; ID = NA; stock unchanged",false, () -> { Object x=o("RepairBooking",null,'R',"Filter",1);eq(-1.0,c(x,"calculateServiceAmount"));eq("NA",c(x,"getServiceId"));eq(new int[]{5,2,4},sf("PartsCatalog","stock")); });
        add("F029","functional","Direct ID sequence","SV900 then SV901",false, () -> { Object x=o("RepairBooking",null,'R',"Filter",1);eq("SV900",c(x,"generateServiceId"));eq("SV901",c(x,"generateServiceId")); });
        add("F030","functional","Repeated services exhaust parts","2000.0 then -1.0; final ID NA; counter 901",false, () -> { Object x=o("RepairBooking",o("Appliance","A1",12),'R',"Motor",2);eq(2000.0,c(x,"calculateServiceAmount"));eq(-1.0,c(x,"calculateServiceAmount"));eq("NA",c(x,"getServiceId"));eq(901,sf("RepairBooking","counter")); });
        add("F031","functional","Appliance aggregation and constructors","same Appliance reference; serial A1",false, () -> { Object a=o("Appliance","A1",12);same(a,c(o("RepairBooking",a,'R',"Filter",1),"getAppliance"));eq("A1",c(a,"getSerialNumber")); });
    }
    public static void main(String[] args)throws Exception {
        java.io.PrintStream judgeOutput=System.out;
        System.setOut(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        System.setErr(new java.io.PrintStream(java.io.OutputStream.nullOutputStream()));
        register();boolean samples=args.length>0&&args[0].equals("samples");
        Path report=args.length>1?Paths.get(args[1]):null;
        if(report!=null)Files.write(report,new byte[0]);
        URL classes=Tester.class.getProtectionDomain().getCodeSource().getLocation();
        int passed=0,total=0;
        for(Case t:tests){
            if(samples&&!t.sample)continue;total++;
            ExecutorService executor=Executors.newSingleThreadExecutor(r->{Thread th=new Thread(r);th.setDaemon(true);return th;});
            Future<String> task=executor.submit(()->{
                try(URLClassLoader loader=new URLClassLoader(new URL[]{classes},ClassLoader.getPlatformClassLoader())){
                    loaders.set(loader);t.check.run();return "passed";
                }catch(Missing e){return "blocked";}catch(Mismatch e){return "failed";}catch(Throwable e){return "runtime_error";}
                finally{loaders.remove();}
            });
            String status;
            try{status=task.get(1500,TimeUnit.MILLISECONDS);}catch(TimeoutException e){status="time_limit";task.cancel(true);}catch(Exception e){status="runtime_error";}
            executor.shutdownNow();if(status.equals("passed"))passed++;
            String row="{\"id\":"+quoted(t.id)+",\"status\":"+quoted(status)+"}";
            if(report!=null)Files.writeString(report,row+"\n",StandardCharsets.UTF_8,StandardOpenOption.APPEND);
            else judgeOutput.println(t.category+" | "+t.name+" | "+status+(status.equals("passed")?"":" | Expected: "+t.expected));
            if(status.equals("time_limit"))break;
        }
        if(report==null)judgeOutput.println("Passed "+passed+" / "+total);
    }
}
