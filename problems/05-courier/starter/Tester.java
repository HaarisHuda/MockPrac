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
        add("S001","structural","ParcelBooking superclass","ParcelBooking extends java.lang.Object",true, () -> { eq("java.lang.Object",type("ParcelBooking").getSuperclass().getName()); });
        add("S002","structural","ParcelBooking visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("ParcelBooking").getModifiers()); });
        add("S003","structural","ParcelBooking.sender","private Sender sender",false, () -> { fieldCheck("ParcelBooking","sender","Sender",2); });
        add("S004","structural","ParcelBooking.weight","private int weight",false, () -> { fieldCheck("ParcelBooking","weight","int",2); });
        add("S005","structural","ParcelBooking.zone","private char zone",false, () -> { fieldCheck("ParcelBooking","zone","char",2); });
        add("S006","structural","ParcelBooking.charge","private float charge",false, () -> { fieldCheck("ParcelBooking","charge","float",2); });
        add("S007","structural","ParcelBooking constructor","public ParcelBooking(Sender sender, int weight, char zone)",false, () -> { constructorCheck("ParcelBooking","Sender,int,char"); });
        add("S008","structural","ParcelBooking.getSender signature","public Sender getSender()",false, () -> { methodCheck("ParcelBooking","getSender","Sender","",1); });
        add("S009","structural","ParcelBooking.getWeight signature","public int getWeight()",false, () -> { methodCheck("ParcelBooking","getWeight","int","",1); });
        add("S010","structural","ParcelBooking.getZone signature","public char getZone()",false, () -> { methodCheck("ParcelBooking","getZone","char","",1); });
        add("S011","structural","ParcelBooking.getCharge signature","public float getCharge()",false, () -> { methodCheck("ParcelBooking","getCharge","float","",1); });
        add("S012","structural","ParcelBooking.setCharge signature","public void setCharge(float charge)",false, () -> { methodCheck("ParcelBooking","setCharge","void","float",1); });
        add("S013","structural","ParcelBooking.calculateCharge signature","public void calculateCharge()",false, () -> { methodCheck("ParcelBooking","calculateCharge","void","",1); });
        add("S014","structural","ParcelBooking exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("ParcelBooking",4,6,1); });
        add("S015","structural","Sender superclass","Sender extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Sender").getSuperclass().getName()); });
        add("S016","structural","Sender visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Sender").getModifiers()); });
        add("S017","structural","Sender.senderId","private String senderId",false, () -> { fieldCheck("Sender","senderId","java.lang.String",2); });
        add("S018","structural","Sender.member","private boolean member",false, () -> { fieldCheck("Sender","member","boolean",2); });
        add("S019","structural","Sender constructor","public Sender(String senderId, boolean member)",false, () -> { constructorCheck("Sender","java.lang.String,boolean"); });
        add("S020","structural","Sender.getSenderId signature","public String getSenderId()",false, () -> { methodCheck("Sender","getSenderId","java.lang.String","",1); });
        add("S021","structural","Sender.calculateConcession signature","public float calculateConcession(float amount)",false, () -> { methodCheck("Sender","calculateConcession","float","float",1); });
        add("S022","structural","Sender exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Sender",2,2,1); });
        add("S023","structural","StandardBooking superclass","StandardBooking extends ParcelBooking",true, () -> { eq("ParcelBooking",type("StandardBooking").getSuperclass().getName()); });
        add("S024","structural","StandardBooking visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("StandardBooking").getModifiers()); });
        add("S025","structural","StandardBooking.packaging","private String packaging",false, () -> { fieldCheck("StandardBooking","packaging","java.lang.String",2); });
        add("S026","structural","StandardBooking constructor","public StandardBooking(Sender sender, int weight, char zone, String packaging)",false, () -> { constructorCheck("StandardBooking","Sender,int,char,java.lang.String"); });
        add("S027","structural","StandardBooking.identifyPackagingCharge signature","public int identifyPackagingCharge()",false, () -> { methodCheck("StandardBooking","identifyPackagingCharge","int","",1); });
        add("S028","structural","StandardBooking.calculateCharge signature","public void calculateCharge()",false, () -> { methodCheck("StandardBooking","calculateCharge","void","",1); });
        add("S029","structural","StandardBooking.calculateCharge superclass call","invoke super.calculateCharge(...) in calculateCharge",false, () -> { callsCheck("StandardBooking","calculateCharge","super.calculateCharge"); });
        add("S030","structural","StandardBooking exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("StandardBooking",1,2,1); });
        add("S031","structural","ExpressBooking superclass","ExpressBooking extends ParcelBooking",true, () -> { eq("ParcelBooking",type("ExpressBooking").getSuperclass().getName()); });
        add("S032","structural","ExpressBooking visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("ExpressBooking").getModifiers()); });
        add("S033","structural","ExpressBooking.deliveryHours","private int deliveryHours",false, () -> { fieldCheck("ExpressBooking","deliveryHours","int",2); });
        add("S034","structural","ExpressBooking constructor","public ExpressBooking(Sender sender, int weight, char zone, int deliveryHours)",false, () -> { constructorCheck("ExpressBooking","Sender,int,char,int"); });
        add("S035","structural","ExpressBooking.identifyExpressCharge signature","public int identifyExpressCharge()",false, () -> { methodCheck("ExpressBooking","identifyExpressCharge","int","",1); });
        add("S036","structural","ExpressBooking.calculateCharge signature","public void calculateCharge()",false, () -> { methodCheck("ExpressBooking","calculateCharge","void","",1); });
        add("S037","structural","ExpressBooking.calculateCharge superclass call","invoke super.calculateCharge(...) in calculateCharge",false, () -> { callsCheck("ExpressBooking","calculateCharge","super.calculateCharge"); });
        add("S038","structural","ExpressBooking exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("ExpressBooking",1,2,1); });
        add("F001","functional","Concession: member True, amount 0","0.0",false, () -> { eq(0.0f,c(o("Sender","S1",true),"calculateConcession",0.0f)); });
        add("F002","functional","Concession: member True, amount 100","10.0",true, () -> { eq(10.0f,c(o("Sender","S1",true),"calculateConcession",100.0f)); });
        add("F003","functional","Concession: member True, amount 250","25.0",false, () -> { eq(25.0f,c(o("Sender","S1",true),"calculateConcession",250.0f)); });
        add("F004","functional","Concession: member False, amount 0","0",false, () -> { eq(0f,c(o("Sender","S1",false),"calculateConcession",0.0f)); });
        add("F005","functional","Concession: member False, amount 100","0",false, () -> { eq(0f,c(o("Sender","S1",false),"calculateConcession",100.0f)); });
        add("F006","functional","Concession: member False, amount 250","0",false, () -> { eq(0f,c(o("Sender","S1",false),"calculateConcession",250.0f)); });
        add("F007","functional","Packaging: Box","60",false, () -> { eq(60,c(o("StandardBooking",o("Sender","S1",false),1,'L',"Box"),"identifyPackagingCharge")); });
        add("F008","functional","Packaging: bOX","60",false, () -> { eq(60,c(o("StandardBooking",o("Sender","S1",false),1,'L',"bOX"),"identifyPackagingCharge")); });
        add("F009","functional","Packaging: Envelope","20",false, () -> { eq(20,c(o("StandardBooking",o("Sender","S1",false),1,'L',"Envelope"),"identifyPackagingCharge")); });
        add("F010","functional","Packaging: Bag","-1",false, () -> { eq(-1,c(o("StandardBooking",o("Sender","S1",false),1,'L',"Bag"),"identifyPackagingCharge")); });
        add("F011","functional","Packaging: None","-1",false, () -> { eq(-1,c(o("StandardBooking",o("Sender","S1",false),1,'L',null),"identifyPackagingCharge")); });
        add("F012","functional","Express surcharge: 0 hours","-1",false, () -> { eq(-1,c(o("ExpressBooking",o("Sender","S1",false),1,'L',0),"identifyExpressCharge")); });
        add("F013","functional","Express surcharge: 11 hours","-1",false, () -> { eq(-1,c(o("ExpressBooking",o("Sender","S1",false),1,'L',11),"identifyExpressCharge")); });
        add("F014","functional","Express surcharge: 12 hours","300",false, () -> { eq(300,c(o("ExpressBooking",o("Sender","S1",false),1,'L',12),"identifyExpressCharge")); });
        add("F015","functional","Express surcharge: 24 hours","150",false, () -> { eq(150,c(o("ExpressBooking",o("Sender","S1",false),1,'L',24),"identifyExpressCharge")); });
        add("F016","functional","Express surcharge: 25 hours","-1",false, () -> { eq(-1,c(o("ExpressBooking",o("Sender","S1",false),1,'L',25),"identifyExpressCharge")); });
        add("F017","functional","Standard: 2 kg, L, Box, member True","charge = 126.0",true, () -> { Object x=o("StandardBooking",o("Sender","S1",true),2,'L',"Box");c(x,"calculateCharge");eq(126.0f,c(x,"getCharge")); });
        add("F018","functional","Standard: 1 kg, l, Envelope, member False","charge = 60.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",false),1,'l',"Envelope");c(x,"calculateCharge");eq(60.0f,c(x,"getCharge")); });
        add("F019","functional","Standard: 20 kg, N, Box, member True","charge = 1314.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",true),20,'N',"Box");c(x,"calculateCharge");eq(1314.0f,c(x,"getCharge")); });
        add("F020","functional","Standard: 0 kg, L, Box, member False","charge = -1.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",false),0,'L',"Box");c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F021","functional","Standard: 21 kg, L, Box, member False","charge = -1.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",false),21,'L',"Box");c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F022","functional","Standard: 2 kg, X, Box, member False","charge = -1.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",false),2,'X',"Box");c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F023","functional","Standard: 2 kg, N, Bag, member False","charge = -1.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",false),2,'N',"Bag");c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F024","functional","Express: 2 kg, N, 12 hours, member True","charge = 426.0",true, () -> { Object x=o("ExpressBooking",o("Sender","S1",true),2,'N',12);c(x,"calculateCharge");eq(426.0f,c(x,"getCharge")); });
        add("F025","functional","Express: 1 kg, L, 24 hours, member False","charge = 190.0",false, () -> { Object x=o("ExpressBooking",o("Sender","S1",false),1,'L',24);c(x,"calculateCharge");eq(190.0f,c(x,"getCharge")); });
        add("F026","functional","Express: 20 kg, n, 24 hours, member True","charge = 1410.0",false, () -> { Object x=o("ExpressBooking",o("Sender","S1",true),20,'n',24);c(x,"calculateCharge");eq(1410.0f,c(x,"getCharge")); });
        add("F027","functional","Express: 0 kg, L, 12 hours, member False","charge = -1.0",false, () -> { Object x=o("ExpressBooking",o("Sender","S1",false),0,'L',12);c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F028","functional","Express: 21 kg, L, 12 hours, member False","charge = -1.0",false, () -> { Object x=o("ExpressBooking",o("Sender","S1",false),21,'L',12);c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F029","functional","Express: 2 kg, X, 12 hours, member False","charge = -1.0",false, () -> { Object x=o("ExpressBooking",o("Sender","S1",false),2,'X',12);c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F030","functional","Express: 2 kg, L, 13 hours, member False","charge = -1.0",false, () -> { Object x=o("ExpressBooking",o("Sender","S1",false),2,'L',13);c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F031","functional","Null sender","charge = -1.0",false, () -> { Object x=o("ExpressBooking",null,2,'L',12);c(x,"calculateCharge");eq(-1.0f,c(x,"getCharge")); });
        add("F032","functional","Repeated calculation","charge remains 126.0",false, () -> { Object x=o("StandardBooking",o("Sender","S1",true),2,'L',"Box");c(x,"calculateCharge");c(x,"calculateCharge");eq(126.0f,c(x,"getCharge")); });
        add("F033","functional","Sender aggregation and superclass constructor","same Sender; weight = 2; zone = N; senderId = S1",false, () -> { Object a=o("Sender","S1",true);Object x=o("ExpressBooking",a,2,'N',12);same(a,c(x,"getSender"));eq(2,c(x,"getWeight"));eq('N',c(x,"getZone"));eq("S1",c(a,"getSenderId")); });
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
