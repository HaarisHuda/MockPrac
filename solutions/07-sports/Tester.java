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
        add("S001","structural","FacilityCatalog superclass","FacilityCatalog extends java.lang.Object",true, () -> { eq("java.lang.Object",type("FacilityCatalog").getSuperclass().getName()); });
        add("S002","structural","FacilityCatalog visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("FacilityCatalog").getModifiers()); });
        add("S003","structural","FacilityCatalog.names","public static String[] names",false, () -> { fieldCheck("FacilityCatalog","names","java.lang.String[]",9); });
        add("S004","structural","FacilityCatalog.hourlyRates","public static int[] hourlyRates",false, () -> { fieldCheck("FacilityCatalog","hourlyRates","int[]",9); });
        add("S005","structural","FacilityCatalog.availableHours","public static int[] availableHours",false, () -> { fieldCheck("FacilityCatalog","availableHours","int[]",9); });
        add("S006","structural","FacilityCatalog constructor","public FacilityCatalog()",false, () -> { constructorCheck("FacilityCatalog",""); });
        add("S007","structural","FacilityCatalog.findIndex signature","public static int findIndex(String facilityName)",false, () -> { methodCheck("FacilityCatalog","findIndex","int","java.lang.String",9); });
        add("S008","structural","FacilityCatalog exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("FacilityCatalog",3,1,1); });
        add("S009","structural","Player superclass","Player extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Player").getSuperclass().getName()); });
        add("S010","structural","Player visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Player").getModifiers()); });
        add("S011","structural","Player.playerId","private String playerId",false, () -> { fieldCheck("Player","playerId","java.lang.String",2); });
        add("S012","structural","Player.membership","private char membership",false, () -> { fieldCheck("Player","membership","char",2); });
        add("S013","structural","Player constructor","public Player(String playerId, char membership)",false, () -> { constructorCheck("Player","java.lang.String,char"); });
        add("S014","structural","Player.getPlayerId signature","public String getPlayerId()",false, () -> { methodCheck("Player","getPlayerId","java.lang.String","",1); });
        add("S015","structural","Player.calculateConcession signature","public float calculateConcession(float amount)",false, () -> { methodCheck("Player","calculateConcession","float","float",1); });
        add("S016","structural","Player exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Player",2,2,1); });
        add("S017","structural","FacilityBooking superclass","FacilityBooking extends java.lang.Object",true, () -> { eq("java.lang.Object",type("FacilityBooking").getSuperclass().getName()); });
        add("S018","structural","FacilityBooking visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("FacilityBooking").getModifiers()); });
        add("S019","structural","FacilityBooking.player","private Player player",false, () -> { fieldCheck("FacilityBooking","player","Player",2); });
        add("S020","structural","FacilityBooking.facilityName","private String facilityName",false, () -> { fieldCheck("FacilityBooking","facilityName","java.lang.String",2); });
        add("S021","structural","FacilityBooking.hours","private int hours",false, () -> { fieldCheck("FacilityBooking","hours","int",2); });
        add("S022","structural","FacilityBooking.amount","private float amount",false, () -> { fieldCheck("FacilityBooking","amount","float",2); });
        add("S023","structural","FacilityBooking.bookingId","private String bookingId",false, () -> { fieldCheck("FacilityBooking","bookingId","java.lang.String",2); });
        add("S024","structural","FacilityBooking.counter","private static int counter",false, () -> { fieldCheck("FacilityBooking","counter","int",10); });
        add("S025","structural","FacilityBooking constructor","public FacilityBooking(Player player, String facilityName, int hours)",false, () -> { constructorCheck("FacilityBooking","Player,java.lang.String,int"); });
        add("S026","structural","FacilityBooking.getPlayer signature","public Player getPlayer()",false, () -> { methodCheck("FacilityBooking","getPlayer","Player","",1); });
        add("S027","structural","FacilityBooking.getAmount signature","public float getAmount()",false, () -> { methodCheck("FacilityBooking","getAmount","float","",1); });
        add("S028","structural","FacilityBooking.getBookingId signature","public String getBookingId()",false, () -> { methodCheck("FacilityBooking","getBookingId","java.lang.String","",1); });
        add("S029","structural","FacilityBooking.validateHours signature","public boolean validateHours()",false, () -> { methodCheck("FacilityBooking","validateHours","boolean","",1); });
        add("S030","structural","FacilityBooking.checkAvailability signature","public int checkAvailability()",false, () -> { methodCheck("FacilityBooking","checkAvailability","int","",1); });
        add("S031","structural","FacilityBooking.generateBookingId signature","public String generateBookingId()",false, () -> { methodCheck("FacilityBooking","generateBookingId","java.lang.String","",1); });
        add("S032","structural","FacilityBooking.bookFacility signature","public void bookFacility()",false, () -> { methodCheck("FacilityBooking","bookFacility","void","",1); });
        add("S033","structural","FacilityBooking exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("FacilityBooking",6,7,1); });
        add("F001","functional","validateHours: -1","false",false, () -> { eq(false,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",-1),"validateHours")); });
        add("F002","functional","validateHours: 0","false",false, () -> { eq(false,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",0),"validateHours")); });
        add("F003","functional","validateHours: 1","true",false, () -> { eq(true,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",1),"validateHours")); });
        add("F004","functional","validateHours: 2","true",false, () -> { eq(true,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",2),"validateHours")); });
        add("F005","functional","validateHours: 3","true",true, () -> { eq(true,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",3),"validateHours")); });
        add("F006","functional","validateHours: 4","false",false, () -> { eq(false,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",4),"validateHours")); });
        add("F007","functional","Concession: P, amount 600","120.0",false, () -> { eq(120.0f,c(o("Player","P1",'P'),"calculateConcession",600.0f)); });
        add("F008","functional","Concession: p, amount 600","120.0",false, () -> { eq(120.0f,c(o("Player","P1",'p'),"calculateConcession",600.0f)); });
        add("F009","functional","Concession: R, amount 600","60.0",false, () -> { eq(60.0f,c(o("Player","P1",'R'),"calculateConcession",600.0f)); });
        add("F010","functional","Concession: N, amount 600","0.0",false, () -> { eq(0.0f,c(o("Player","P1",'N'),"calculateConcession",600.0f)); });
        add("F011","functional","Concession: X, amount 600","-1.0",false, () -> { eq(-1.0f,c(o("Player","P1",'X'),"calculateConcession",600.0f)); });
        add("F012","functional","checkAvailability: Badminton, 1 hours","index = 0; capacity unchanged",false, () -> { eq(0,c(o("FacilityBooking",o("Player","P1",'N'),"Badminton",1),"checkAvailability"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F013","functional","checkAvailability: tennis, 3 hours","index = 1; capacity unchanged",true, () -> { eq(1,c(o("FacilityBooking",o("Player","P1",'N'),"tennis",3),"checkAvailability"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F014","functional","checkAvailability: Swimming, 3 hours","index = 2; capacity unchanged",false, () -> { eq(2,c(o("FacilityBooking",o("Player","P1",'N'),"Swimming",3),"checkAvailability"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F015","functional","checkAvailability: Football, 1 hours","index = -1; capacity unchanged",false, () -> { eq(-1,c(o("FacilityBooking",o("Player","P1",'N'),"Football",1),"checkAvailability"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F016","functional","checkAvailability: Tennis, 0 hours","index = -1; capacity unchanged",false, () -> { eq(-1,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",0),"checkAvailability"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F017","functional","checkAvailability: Tennis, 4 hours","index = -1; capacity unchanged",false, () -> { eq(-1,c(o("FacilityBooking",o("Player","P1",'N'),"Tennis",4),"checkAvailability"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F018","functional","bookFacility: Badminton, 2, member P","amount = 320.0; ID = SP700; hours = [4, 4, 8]",true, () -> { Object x=o("FacilityBooking",o("Player","P1",'P'),"Badminton",2);c(x,"bookFacility");eq(320.0f,c(x,"getAmount"));eq("SP700",c(x,"getBookingId"));eq(new int[]{4,4,8},sf("FacilityCatalog","availableHours")); });
        add("F019","functional","bookFacility: Tennis, 3, member R","amount = 1080.0; ID = SP700; hours = [6, 1, 8]",false, () -> { Object x=o("FacilityBooking",o("Player","P1",'R'),"Tennis",3);c(x,"bookFacility");eq(1080.0f,c(x,"getAmount"));eq("SP700",c(x,"getBookingId"));eq(new int[]{6,1,8},sf("FacilityCatalog","availableHours")); });
        add("F020","functional","bookFacility: Swimming, 1, member N","amount = 150.0; ID = SP700; hours = [6, 4, 7]",false, () -> { Object x=o("FacilityBooking",o("Player","P1",'N'),"Swimming",1);c(x,"bookFacility");eq(150.0f,c(x,"getAmount"));eq("SP700",c(x,"getBookingId"));eq(new int[]{6,4,7},sf("FacilityCatalog","availableHours")); });
        add("F021","functional","bookFacility: Tennis, 1, member X","amount = -1.0; ID = NA; hours = [6, 4, 8]",false, () -> { Object x=o("FacilityBooking",o("Player","P1",'X'),"Tennis",1);c(x,"bookFacility");eq(-1.0f,c(x,"getAmount"));eq("NA",c(x,"getBookingId"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F022","functional","bookFacility: Tennis, 4, member P","amount = -1.0; ID = NA; hours = [6, 4, 8]",false, () -> { Object x=o("FacilityBooking",o("Player","P1",'P'),"Tennis",4);c(x,"bookFacility");eq(-1.0f,c(x,"getAmount"));eq("NA",c(x,"getBookingId"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F023","functional","bookFacility: Football, 1, member N","amount = -1.0; ID = NA; hours = [6, 4, 8]",false, () -> { Object x=o("FacilityBooking",o("Player","P1",'N'),"Football",1);c(x,"bookFacility");eq(-1.0f,c(x,"getAmount"));eq("NA",c(x,"getBookingId"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F024","functional","Two bookings exactly exhaust capacity","IDs SP700, SP701; Tennis capacity = 0",false, () -> { Object p=o("Player","P1",'N');Object a=o("FacilityBooking",p,"Tennis",3),b=o("FacilityBooking",p,"Tennis",1);c(a,"bookFacility");c(b,"bookFacility");eq("SP700",c(a,"getBookingId"));eq("SP701",c(b,"getBookingId"));eq(0,((int[])sf("FacilityCatalog","availableHours"))[1]); });
        add("F025","functional","Insufficient remaining hours","second availability = -1; amount = -1.0; counter = 701",false, () -> { Object p=o("Player","P1",'N');c(o("FacilityBooking",p,"Tennis",3),"bookFacility");Object b=o("FacilityBooking",p,"Tennis",2);eq(-1,c(b,"checkAvailability"));c(b,"bookFacility");eq(-1.0f,c(b,"getAmount"));eq(701,sf("FacilityBooking","counter")); });
        add("F026","functional","Null player","amount = -1.0; capacity unchanged",false, () -> { Object x=o("FacilityBooking",null,"Tennis",1);c(x,"bookFacility");eq(-1.0f,c(x,"getAmount"));eq(new int[]{6,4,8},sf("FacilityCatalog","availableHours")); });
        add("F027","functional","Direct IDs","SP700 then SP701",false, () -> { Object x=o("FacilityBooking",null,"Unknown",0);eq("SP700",c(x,"generateBookingId"));eq("SP701",c(x,"generateBookingId")); });
        add("F028","functional","Player aggregation","same Player reference; playerId = P1",false, () -> { Object p=o("Player","P1",'N');same(p,c(o("FacilityBooking",p,"Tennis",1),"getPlayer"));eq("P1",c(p,"getPlayerId")); });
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
