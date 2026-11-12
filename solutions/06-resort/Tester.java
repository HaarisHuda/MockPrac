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
        add("S001","structural","Reservation superclass","Reservation extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Reservation").getSuperclass().getName()); });
        add("S002","structural","Reservation visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Reservation").getModifiers()); });
        add("S003","structural","Reservation.guest","private Guest guest",false, () -> { fieldCheck("Reservation","guest","Guest",2); });
        add("S004","structural","Reservation.nights","private int nights",false, () -> { fieldCheck("Reservation","nights","int",2); });
        add("S005","structural","Reservation constructor","public Reservation(Guest guest, int nights)",false, () -> { constructorCheck("Reservation","Guest,int"); });
        add("S006","structural","Reservation.getGuest signature","public Guest getGuest()",false, () -> { methodCheck("Reservation","getGuest","Guest","",1); });
        add("S007","structural","Reservation.getNights signature","public int getNights()",false, () -> { methodCheck("Reservation","getNights","int","",1); });
        add("S008","structural","Reservation.validateNights signature","public boolean validateNights()",false, () -> { methodCheck("Reservation","validateNights","boolean","",1); });
        add("S009","structural","Reservation.calculateBill signature","public double calculateBill()",false, () -> { methodCheck("Reservation","calculateBill","double","",1); });
        add("S010","structural","Reservation exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Reservation",2,4,1); });
        add("S011","structural","Guest superclass","Guest extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Guest").getSuperclass().getName()); });
        add("S012","structural","Guest visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Guest").getModifiers()); });
        add("S013","structural","Guest.guestId","private String guestId",false, () -> { fieldCheck("Guest","guestId","java.lang.String",2); });
        add("S014","structural","Guest.tier","private char tier",false, () -> { fieldCheck("Guest","tier","char",2); });
        add("S015","structural","Guest constructor","public Guest(String guestId, char tier)",false, () -> { constructorCheck("Guest","java.lang.String,char"); });
        add("S016","structural","Guest.getGuestId signature","public String getGuestId()",false, () -> { methodCheck("Guest","getGuestId","java.lang.String","",1); });
        add("S017","structural","Guest.calculateDiscount signature","public float calculateDiscount(float roomAmount)",false, () -> { methodCheck("Guest","calculateDiscount","float","float",1); });
        add("S018","structural","Guest exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Guest",2,2,1); });
        add("S019","structural","ResortReservation superclass","ResortReservation extends Reservation",true, () -> { eq("Reservation",type("ResortReservation").getSuperclass().getName()); });
        add("S020","structural","ResortReservation visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("ResortReservation").getModifiers()); });
        add("S021","structural","ResortReservation.roomType","private String roomType",false, () -> { fieldCheck("ResortReservation","roomType","java.lang.String",2); });
        add("S022","structural","ResortReservation.services","private String[] services",false, () -> { fieldCheck("ResortReservation","services","java.lang.String[]",2); });
        add("S023","structural","ResortReservation.serviceDetails","private static String[][] serviceDetails",false, () -> { fieldCheck("ResortReservation","serviceDetails","java.lang.String[][]",10); });
        add("S024","structural","ResortReservation constructor","public ResortReservation(Guest guest, int nights, String roomType, String[] services)",false, () -> { constructorCheck("ResortReservation","Guest,int,java.lang.String,java.lang.String[]"); });
        add("S025","structural","ResortReservation.calculateServiceCharge signature","public float calculateServiceCharge()",false, () -> { methodCheck("ResortReservation","calculateServiceCharge","float","",1); });
        add("S026","structural","ResortReservation.calculateBill signature","public double calculateBill()",false, () -> { methodCheck("ResortReservation","calculateBill","double","",1); });
        add("S027","structural","ResortReservation exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("ResortReservation",3,2,1); });
        add("S028","structural","RoomRates superclass","RoomRates extends java.lang.Object",true, () -> { eq("java.lang.Object",type("RoomRates").getSuperclass().getName()); });
        add("S029","structural","RoomRates visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("RoomRates").getModifiers()); });
        add("S030","structural","RoomRates.types","private static String[] types",false, () -> { fieldCheck("RoomRates","types","java.lang.String[]",10); });
        add("S031","structural","RoomRates.rates","private static int[] rates",false, () -> { fieldCheck("RoomRates","rates","int[]",10); });
        add("S032","structural","RoomRates constructor","public RoomRates()",false, () -> { constructorCheck("RoomRates",""); });
        add("S033","structural","RoomRates.findRate signature","public static int findRate(String roomType)",false, () -> { methodCheck("RoomRates","findRate","int","java.lang.String",9); });
        add("S034","structural","RoomRates exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("RoomRates",2,1,1); });
        add("F001","functional","Guest discount: tier G, room amount 2000","300.0",true, () -> { eq(300.0f,c(o("Guest","G1",'G'),"calculateDiscount",2000.0f)); });
        add("F002","functional","Guest discount: tier g, room amount 2000","300.0",false, () -> { eq(300.0f,c(o("Guest","G1",'g'),"calculateDiscount",2000.0f)); });
        add("F003","functional","Guest discount: tier S, room amount 2000","200.0",false, () -> { eq(200.0f,c(o("Guest","G1",'S'),"calculateDiscount",2000.0f)); });
        add("F004","functional","Guest discount: tier s, room amount 2000","200.0",false, () -> { eq(200.0f,c(o("Guest","G1",'s'),"calculateDiscount",2000.0f)); });
        add("F005","functional","Guest discount: tier N, room amount 2000","0.0",false, () -> { eq(0.0f,c(o("Guest","G1",'N'),"calculateDiscount",2000.0f)); });
        add("F006","functional","Guest discount: tier X, room amount 2000","-1.0",false, () -> { eq(-1.0f,c(o("Guest","G1",'X'),"calculateDiscount",2000.0f)); });
        add("F007","functional","Room rate: Standard","2000",false, () -> { eq(2000,s("RoomRates","findRate",(Object)"Standard")); });
        add("F008","functional","Room rate: standard","2000",false, () -> { eq(2000,s("RoomRates","findRate",(Object)"standard")); });
        add("F009","functional","Room rate: Deluxe","3500",false, () -> { eq(3500,s("RoomRates","findRate",(Object)"Deluxe")); });
        add("F010","functional","Room rate: SUITE","5000",false, () -> { eq(5000,s("RoomRates","findRate",(Object)"SUITE")); });
        add("F011","functional","Room rate: Cabin","-1",false, () -> { eq(-1,s("RoomRates","findRate",(Object)"Cabin")); });
        add("F012","functional","Room rate: None","-1",false, () -> { eq(-1,s("RoomRates","findRate",(Object)null)); });
        add("F013","functional","Service charge: new String[]{}","0.0",false, () -> { eq(0.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{}),"calculateServiceCharge")); });
        add("F014","functional","Service charge: new String[]{\"Breakfast\"}","300.0",false, () -> { eq(300.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{"Breakfast"}),"calculateServiceCharge")); });
        add("F015","functional","Service charge: new String[]{\"Breakfast\",\"Airport\"}","1100.0",true, () -> { eq(1100.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{"Breakfast","Airport"}),"calculateServiceCharge")); });
        add("F016","functional","Service charge: new String[]{\"spa\",\"Spa\"}","2400.0",false, () -> { eq(2400.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{"spa","Spa"}),"calculateServiceCharge")); });
        add("F017","functional","Service charge: new String[]{\"Unknown\"}","-1.0",false, () -> { eq(-1.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{"Unknown"}),"calculateServiceCharge")); });
        add("F018","functional","Service charge: new String[]{\"Breakfast\",\"Unknown\"}","-1.0",false, () -> { eq(-1.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{"Breakfast","Unknown"}),"calculateServiceCharge")); });
        add("F019","functional","Service charge: null","-1.0",false, () -> { eq(-1.0f,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",null),"calculateServiceCharge")); });
        add("F020","functional","Bill: 2 nights, Deluxe, tier G, new String[]{\"Breakfast\",\"Airport\"}","7050.0",true, () -> { eq(7050.0,c(o("ResortReservation",o("Guest","G1",'G'),2,"Deluxe",new String[]{"Breakfast","Airport"}),"calculateBill")); });
        add("F021","functional","Bill: 1 nights, Standard, tier N, new String[]{}","2000.0",false, () -> { eq(2000.0,c(o("ResortReservation",o("Guest","G1",'N'),1,"Standard",new String[]{}),"calculateBill")); });
        add("F022","functional","Bill: 14 nights, Suite, tier S, new String[]{\"Spa\"}","64200.0",false, () -> { eq(64200.0,c(o("ResortReservation",o("Guest","G1",'S'),14,"Suite",new String[]{"Spa"}),"calculateBill")); });
        add("F023","functional","Bill: 0 nights, Standard, tier N, new String[]{}","-1.0",false, () -> { eq(-1.0,c(o("ResortReservation",o("Guest","G1",'N'),0,"Standard",new String[]{}),"calculateBill")); });
        add("F024","functional","Bill: 15 nights, Standard, tier N, new String[]{}","-1.0",false, () -> { eq(-1.0,c(o("ResortReservation",o("Guest","G1",'N'),15,"Standard",new String[]{}),"calculateBill")); });
        add("F025","functional","Bill: 2 nights, Cabin, tier N, new String[]{}","-1.0",false, () -> { eq(-1.0,c(o("ResortReservation",o("Guest","G1",'N'),2,"Cabin",new String[]{}),"calculateBill")); });
        add("F026","functional","Bill: 2 nights, Standard, tier X, new String[]{}","-1.0",false, () -> { eq(-1.0,c(o("ResortReservation",o("Guest","G1",'X'),2,"Standard",new String[]{}),"calculateBill")); });
        add("F027","functional","Bill: 2 nights, Standard, tier N, null","-1.0",false, () -> { eq(-1.0,c(o("ResortReservation",o("Guest","G1",'N'),2,"Standard",null),"calculateBill")); });
        add("F028","functional","Bill: 2 nights, Standard, tier N, new String[]{\"Unknown\"}","-1.0",false, () -> { eq(-1.0,c(o("ResortReservation",o("Guest","G1",'N'),2,"Standard",new String[]{"Unknown"}),"calculateBill")); });
        add("F029","functional","Null guest","bill = -1.0",false, () -> { eq(-1.0,c(o("ResortReservation",null,1,"Standard",new String[]{}),"calculateBill")); });
        add("F030","functional","Repeated calculation","bill = 7050.0 on both calls",false, () -> { Object x=o("ResortReservation",o("Guest","G1",'G'),2,"Deluxe",new String[]{"Breakfast","Airport"});eq(7050.0,c(x,"calculateBill"));eq(7050.0,c(x,"calculateBill")); });
        add("F031","functional","Guest aggregation and constructors","same Guest; nights = 2; guestId = G1",false, () -> { Object a=o("Guest","G1",'N');Object x=o("ResortReservation",a,2,"Suite",new String[]{});same(a,c(x,"getGuest"));eq(2,c(x,"getNights"));eq("G1",c(a,"getGuestId")); });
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
