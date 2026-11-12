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
        add("S001","structural","WorkspaceRental superclass","WorkspaceRental extends java.lang.Object",true, () -> { eq("java.lang.Object",type("WorkspaceRental").getSuperclass().getName()); });
        add("S002","structural","WorkspaceRental visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("WorkspaceRental").getModifiers()); });
        add("S003","structural","WorkspaceRental.area","private int area",false, () -> { fieldCheck("WorkspaceRental","area","int",2); });
        add("S004","structural","WorkspaceRental.deposit","private float deposit",false, () -> { fieldCheck("WorkspaceRental","deposit","float",2); });
        add("S005","structural","WorkspaceRental constructor","public WorkspaceRental(int area)",false, () -> { constructorCheck("WorkspaceRental","int"); });
        add("S006","structural","WorkspaceRental.getArea signature","public int getArea()",false, () -> { methodCheck("WorkspaceRental","getArea","int","",1); });
        add("S007","structural","WorkspaceRental.getDeposit signature","public float getDeposit()",false, () -> { methodCheck("WorkspaceRental","getDeposit","float","",1); });
        add("S008","structural","WorkspaceRental.setDeposit signature","public void setDeposit(float deposit)",false, () -> { methodCheck("WorkspaceRental","setDeposit","void","float",1); });
        add("S009","structural","WorkspaceRental.calculateDeposit signature","public void calculateDeposit()",false, () -> { methodCheck("WorkspaceRental","calculateDeposit","void","",1); });
        add("S010","structural","WorkspaceRental exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("WorkspaceRental",2,4,1); });
        add("S011","structural","OfficeForRent superclass","OfficeForRent extends WorkspaceRental",true, () -> { eq("WorkspaceRental",type("OfficeForRent").getSuperclass().getName()); });
        add("S012","structural","OfficeForRent visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("OfficeForRent").getModifiers()); });
        add("S013","structural","OfficeForRent.seats","private int seats",false, () -> { fieldCheck("OfficeForRent","seats","int",2); });
        add("S014","structural","OfficeForRent.facilities","private String[] facilities",false, () -> { fieldCheck("OfficeForRent","facilities","java.lang.String[]",2); });
        add("S015","structural","OfficeForRent.facilityDetails","private static String[][] facilityDetails",false, () -> { fieldCheck("OfficeForRent","facilityDetails","java.lang.String[][]",10); });
        add("S016","structural","OfficeForRent constructor","public OfficeForRent(int area, int seats, String[] facilities)",false, () -> { constructorCheck("OfficeForRent","int,int,java.lang.String[]"); });
        add("S017","structural","OfficeForRent.getSeats signature","public int getSeats()",false, () -> { methodCheck("OfficeForRent","getSeats","int","",1); });
        add("S018","structural","OfficeForRent.getFacilities signature","public String[] getFacilities()",false, () -> { methodCheck("OfficeForRent","getFacilities","java.lang.String[]","",1); });
        add("S019","structural","OfficeForRent.validateSeats signature","public boolean validateSeats()",false, () -> { methodCheck("OfficeForRent","validateSeats","boolean","",1); });
        add("S020","structural","OfficeForRent.calculateDeposit signature","public void calculateDeposit()",false, () -> { methodCheck("OfficeForRent","calculateDeposit","void","",1); });
        add("S021","structural","OfficeForRent.calculateDeposit superclass call","invoke super.calculateDeposit(...) in calculateDeposit",false, () -> { callsCheck("OfficeForRent","calculateDeposit","super.calculateDeposit"); });
        add("S022","structural","OfficeForRent exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("OfficeForRent",3,4,1); });
        add("S023","structural","ShopForRent superclass","ShopForRent extends WorkspaceRental",true, () -> { eq("WorkspaceRental",type("ShopForRent").getSuperclass().getName()); });
        add("S024","structural","ShopForRent visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("ShopForRent").getModifiers()); });
        add("S025","structural","ShopForRent.shopType","private char shopType",false, () -> { fieldCheck("ShopForRent","shopType","char",2); });
        add("S026","structural","ShopForRent constructor","public ShopForRent(int area, char shopType)",false, () -> { constructorCheck("ShopForRent","int,char"); });
        add("S027","structural","ShopForRent.identifyShopCharge signature","public int identifyShopCharge()",false, () -> { methodCheck("ShopForRent","identifyShopCharge","int","",1); });
        add("S028","structural","ShopForRent.calculateDeposit signature","public void calculateDeposit()",false, () -> { methodCheck("ShopForRent","calculateDeposit","void","",1); });
        add("S029","structural","ShopForRent.calculateDeposit superclass call","invoke super.calculateDeposit(...) in calculateDeposit",false, () -> { callsCheck("ShopForRent","calculateDeposit","super.calculateDeposit"); });
        add("S030","structural","ShopForRent exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("ShopForRent",1,2,1); });
        add("F001","functional","validateSeats: -1","false",false, () -> { eq(false, c(o("OfficeForRent",500,-1,new String[]{"Parking"}),"validateSeats")); });
        add("F002","functional","validateSeats: 0","false",false, () -> { eq(false, c(o("OfficeForRent",500,0,new String[]{"Parking"}),"validateSeats")); });
        add("F003","functional","validateSeats: 1","true",true, () -> { eq(true, c(o("OfficeForRent",500,1,new String[]{"Parking"}),"validateSeats")); });
        add("F004","functional","validateSeats: 25","true",false, () -> { eq(true, c(o("OfficeForRent",500,25,new String[]{"Parking"}),"validateSeats")); });
        add("F005","functional","validateSeats: 50","true",false, () -> { eq(true, c(o("OfficeForRent",500,50,new String[]{"Parking"}),"validateSeats")); });
        add("F006","functional","validateSeats: 51","false",true, () -> { eq(false, c(o("OfficeForRent",500,51,new String[]{"Parking"}),"validateSeats")); });
        add("F007","functional","validateSeats: 100","false",false, () -> { eq(false, c(o("OfficeForRent",500,100,new String[]{"Parking"}),"validateSeats")); });
        add("F008","functional","identifyShopCharge: A","45000",true, () -> { eq(45000,c(o("ShopForRent",500,'A'),"identifyShopCharge")); });
        add("F009","functional","identifyShopCharge: a","45000",false, () -> { eq(45000,c(o("ShopForRent",500,'a'),"identifyShopCharge")); });
        add("F010","functional","identifyShopCharge: B","30000",false, () -> { eq(30000,c(o("ShopForRent",500,'B'),"identifyShopCharge")); });
        add("F011","functional","identifyShopCharge: b","30000",false, () -> { eq(30000,c(o("ShopForRent",500,'b'),"identifyShopCharge")); });
        add("F012","functional","identifyShopCharge: C","25000",false, () -> { eq(25000,c(o("ShopForRent",500,'C'),"identifyShopCharge")); });
        add("F013","functional","identifyShopCharge: c","25000",false, () -> { eq(25000,c(o("ShopForRent",500,'c'),"identifyShopCharge")); });
        add("F014","functional","identifyShopCharge: X","-1",false, () -> { eq(-1,c(o("ShopForRent",500,'X'),"identifyShopCharge")); });
        add("F015","functional","identifyShopCharge: 1","-1",false, () -> { eq(-1,c(o("ShopForRent",500,'1'),"identifyShopCharge")); });
        add("F016","functional","Office deposit: area=500, seats=5, facilities=new String[]{\"Parking\",\"Security\"}","deposit = 16400.0",true, () -> { Object x=o("OfficeForRent",500,5,new String[]{"Parking","Security"}); c(x,"calculateDeposit"); eq(16400.0f,c(x,"getDeposit")); });
        add("F017","functional","Office deposit: area=100, seats=1, facilities=new String[]{\"Security\"}","deposit = 4200.0",false, () -> { Object x=o("OfficeForRent",100,1,new String[]{"Security"}); c(x,"calculateDeposit"); eq(4200.0f,c(x,"getDeposit")); });
        add("F018","functional","Office deposit: area=10000, seats=50, facilities=new String[]{\"PowerBackup\"}","deposit = 162900.0",false, () -> { Object x=o("OfficeForRent",10000,50,new String[]{"PowerBackup"}); c(x,"calculateDeposit"); eq(162900.0f,c(x,"getDeposit")); });
        add("F019","functional","Office deposit: area=99, seats=2, facilities=new String[]{\"Parking\"}","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",99,2,new String[]{"Parking"}); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F020","functional","Office deposit: area=10001, seats=2, facilities=new String[]{\"Parking\"}","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",10001,2,new String[]{"Parking"}); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F021","functional","Office deposit: area=500, seats=0, facilities=new String[]{\"Parking\"}","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",500,0,new String[]{"Parking"}); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F022","functional","Office deposit: area=500, seats=51, facilities=new String[]{\"Parking\"}","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",500,51,new String[]{"Parking"}); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F023","functional","Office deposit: area=500, seats=2, facilities=null","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",500,2,null); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F024","functional","Office deposit: area=500, seats=2, facilities=new String[]{}","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",500,2,new String[]{}); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F025","functional","Office deposit: area=500, seats=2, facilities=new String[]{\"Cafeteria\"}","deposit = -1.0",false, () -> { Object x=o("OfficeForRent",500,2,new String[]{"Cafeteria"}); c(x,"calculateDeposit"); eq(-1.0f,c(x,"getDeposit")); });
        add("F026","functional","Office deposit: area=500, seats=2, facilities=new String[]{\"pArKiNg\",\"Unknown\"}","deposit = 10800.0",false, () -> { Object x=o("OfficeForRent",500,2,new String[]{"pArKiNg","Unknown"}); c(x,"calculateDeposit"); eq(10800.0f,c(x,"getDeposit")); });
        add("F027","functional","Shop deposit: area=100, type=A","deposit = 46000.0",false, () -> { Object x=o("ShopForRent",100,'A');c(x,"calculateDeposit");eq(46000.0f,c(x,"getDeposit")); });
        add("F028","functional","Shop deposit: area=10000, type=B","deposit = 130000.0",false, () -> { Object x=o("ShopForRent",10000,'B');c(x,"calculateDeposit");eq(130000.0f,c(x,"getDeposit")); });
        add("F029","functional","Shop deposit: area=500, type=c","deposit = 30000.0",false, () -> { Object x=o("ShopForRent",500,'c');c(x,"calculateDeposit");eq(30000.0f,c(x,"getDeposit")); });
        add("F030","functional","Shop deposit: area=99, type=A","deposit = -1.0",false, () -> { Object x=o("ShopForRent",99,'A');c(x,"calculateDeposit");eq(-1.0f,c(x,"getDeposit")); });
        add("F031","functional","Shop deposit: area=10001, type=A","deposit = -1.0",false, () -> { Object x=o("ShopForRent",10001,'A');c(x,"calculateDeposit");eq(-1.0f,c(x,"getDeposit")); });
        add("F032","functional","Shop deposit: area=500, type=X","deposit = -1.0",false, () -> { Object x=o("ShopForRent",500,'X');c(x,"calculateDeposit");eq(-1.0f,c(x,"getDeposit")); });
        add("F033","functional","Office repeated calculation","deposit remains 10800.0",false, () -> { Object x=o("OfficeForRent",500,2,new String[]{"Parking"});c(x,"calculateDeposit");c(x,"calculateDeposit");eq(10800.0f,c(x,"getDeposit")); });
        add("F034","functional","Office constructor retains array","same facilities reference; seats = 3; area = 500",false, () -> { String[] a={"Parking"};Object x=o("OfficeForRent",500,3,a);same(a,c(x,"getFacilities"));eq(3,c(x,"getSeats"));eq(500,c(x,"getArea")); });
        add("F035","functional","Base setter/getter","deposit = 42.5",false, () -> { Object x=o("WorkspaceRental",500);c(x,"setDeposit",42.5f);eq(42.5f,c(x,"getDeposit")); });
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
