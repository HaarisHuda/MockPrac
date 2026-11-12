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
        add("S001","structural","BookCatalog superclass","BookCatalog extends java.lang.Object",true, () -> { eq("java.lang.Object",type("BookCatalog").getSuperclass().getName()); });
        add("S002","structural","BookCatalog visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("BookCatalog").getModifiers()); });
        add("S003","structural","BookCatalog.titles","public static String[] titles",false, () -> { fieldCheck("BookCatalog","titles","java.lang.String[]",9); });
        add("S004","structural","BookCatalog.prices","public static float[] prices",false, () -> { fieldCheck("BookCatalog","prices","float[]",9); });
        add("S005","structural","BookCatalog.stock","public static int[] stock",false, () -> { fieldCheck("BookCatalog","stock","int[]",9); });
        add("S006","structural","BookCatalog constructor","public BookCatalog()",false, () -> { constructorCheck("BookCatalog",""); });
        add("S007","structural","BookCatalog.findPrice signature","public float findPrice(String title)",false, () -> { methodCheck("BookCatalog","findPrice","float","java.lang.String",1); });
        add("S008","structural","BookCatalog exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("BookCatalog",3,1,1); });
        add("S009","structural","BookOrder superclass","BookOrder extends java.lang.Object",true, () -> { eq("java.lang.Object",type("BookOrder").getSuperclass().getName()); });
        add("S010","structural","BookOrder visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("BookOrder").getModifiers()); });
        add("S011","structural","BookOrder.title","private String title",false, () -> { fieldCheck("BookOrder","title","java.lang.String",2); });
        add("S012","structural","BookOrder.quantity","private int quantity",false, () -> { fieldCheck("BookOrder","quantity","int",2); });
        add("S013","structural","BookOrder.paymentMode","private String paymentMode",false, () -> { fieldCheck("BookOrder","paymentMode","java.lang.String",2); });
        add("S014","structural","BookOrder.orderPrice","private double orderPrice",false, () -> { fieldCheck("BookOrder","orderPrice","double",2); });
        add("S015","structural","BookOrder.trackingId","private String trackingId",false, () -> { fieldCheck("BookOrder","trackingId","java.lang.String",2); });
        add("S016","structural","BookOrder.counter","private static int counter",false, () -> { fieldCheck("BookOrder","counter","int",10); });
        add("S017","structural","BookOrder constructor","public BookOrder(String title, int quantity, String paymentMode)",false, () -> { constructorCheck("BookOrder","java.lang.String,int,java.lang.String"); });
        add("S018","structural","BookOrder.getTitle signature","public String getTitle()",false, () -> { methodCheck("BookOrder","getTitle","java.lang.String","",1); });
        add("S019","structural","BookOrder.getQuantity signature","public int getQuantity()",false, () -> { methodCheck("BookOrder","getQuantity","int","",1); });
        add("S020","structural","BookOrder.getPaymentMode signature","public String getPaymentMode()",false, () -> { methodCheck("BookOrder","getPaymentMode","java.lang.String","",1); });
        add("S021","structural","BookOrder.getOrderPrice signature","public double getOrderPrice()",false, () -> { methodCheck("BookOrder","getOrderPrice","double","",1); });
        add("S022","structural","BookOrder.setOrderPrice signature","public void setOrderPrice(double orderPrice)",false, () -> { methodCheck("BookOrder","setOrderPrice","void","double",1); });
        add("S023","structural","BookOrder.getTrackingId signature","public String getTrackingId()",false, () -> { methodCheck("BookOrder","getTrackingId","java.lang.String","",1); });
        add("S024","structural","BookOrder.setTrackingId signature","public void setTrackingId(String trackingId)",false, () -> { methodCheck("BookOrder","setTrackingId","void","java.lang.String",1); });
        add("S025","structural","BookOrder.generateTrackingId signature","public String generateTrackingId()",false, () -> { methodCheck("BookOrder","generateTrackingId","java.lang.String","",1); });
        add("S026","structural","BookOrder exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("BookOrder",6,8,1); });
        add("S027","structural","OnlineBookstore superclass","OnlineBookstore extends BookCatalog",true, () -> { eq("BookCatalog",type("OnlineBookstore").getSuperclass().getName()); });
        add("S028","structural","OnlineBookstore visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("OnlineBookstore").getModifiers()); });
        add("S029","structural","OnlineBookstore.order","private BookOrder order",false, () -> { fieldCheck("OnlineBookstore","order","BookOrder",2); });
        add("S030","structural","OnlineBookstore.discountPercentage","private int discountPercentage",false, () -> { fieldCheck("OnlineBookstore","discountPercentage","int",2); });
        add("S031","structural","OnlineBookstore constructor","public OnlineBookstore(BookOrder order)",false, () -> { constructorCheck("OnlineBookstore","BookOrder"); });
        add("S032","structural","OnlineBookstore.getOrder signature","public BookOrder getOrder()",false, () -> { methodCheck("OnlineBookstore","getOrder","BookOrder","",1); });
        add("S033","structural","OnlineBookstore.identifyDiscount signature","public void identifyDiscount()",false, () -> { methodCheck("OnlineBookstore","identifyDiscount","void","",1); });
        add("S034","structural","OnlineBookstore.checkStock signature","public int checkStock()",false, () -> { methodCheck("OnlineBookstore","checkStock","int","",1); });
        add("S035","structural","OnlineBookstore.findPrice signature","public float findPrice(String title)",false, () -> { methodCheck("OnlineBookstore","findPrice","float","java.lang.String",1); });
        add("S036","structural","OnlineBookstore.findPrice superclass call","invoke super.findPrice(...) in findPrice",false, () -> { callsCheck("OnlineBookstore","findPrice","super.findPrice"); });
        add("S037","structural","OnlineBookstore.dispatchOrder signature","public void dispatchOrder()",false, () -> { methodCheck("OnlineBookstore","dispatchOrder","void","",1); });
        add("S038","structural","OnlineBookstore exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("OnlineBookstore",2,5,1); });
        add("F001","functional","identifyDiscount: Prepaid","discountPercentage = 5",true, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"Prepaid"));c(x,"identifyDiscount");eq(5,f(x,"discountPercentage")); });
        add("F002","functional","identifyDiscount: COD","discountPercentage = 0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"COD"));c(x,"identifyDiscount");eq(0,f(x,"discountPercentage")); });
        add("F003","functional","identifyDiscount: prepaid","discountPercentage = -1",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"prepaid"));c(x,"identifyDiscount");eq(-1,f(x,"discountPercentage")); });
        add("F004","functional","identifyDiscount: Card","discountPercentage = -1",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"Card"));c(x,"identifyDiscount");eq(-1,f(x,"discountPercentage")); });
        add("F005","functional","identifyDiscount: None","discountPercentage = -1",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,null));c(x,"identifyDiscount");eq(-1,f(x,"discountPercentage")); });
        add("F006","functional","checkStock: Java, quantity 1","return = 1; Java stock = 9",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"COD"));eq(1,c(x,"checkStock"));eq(9,((int[])sf("BookCatalog","stock"))[0]); });
        add("F007","functional","checkStock: Java, quantity 10","return = 10; Java stock = 0",true, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",10,"COD"));eq(10,c(x,"checkStock"));eq(0,((int[])sf("BookCatalog","stock"))[0]); });
        add("F008","functional","checkStock: Java, quantity 11","return = -1; Java stock = 10",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",11,"COD"));eq(-1,c(x,"checkStock"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F009","functional","checkStock: Java, quantity 0","return = -1; Java stock = 10",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",0,"COD"));eq(-1,c(x,"checkStock"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F010","functional","checkStock: Java, quantity -1","return = -1; Java stock = 10",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",-1,"COD"));eq(-1,c(x,"checkStock"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F011","functional","checkStock: java, quantity 1","return = -1; Java stock = 10",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","java",1,"COD"));eq(-1,c(x,"checkStock"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F012","functional","checkStock: Unknown, quantity 1","return = -1; Java stock = 10",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Unknown",1,"COD"));eq(-1,c(x,"checkStock"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F013","functional","checkStock: Networks, quantity 20","return = 20; Java stock = 10",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Networks",20,"COD"));eq(20,c(x,"checkStock"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F014","functional","findPrice: Java, Prepaid","380.0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"Prepaid"));eq(380.0f,c(x,"findPrice","Java"));eq(new int[]{10,20,15},sf("BookCatalog","stock")); });
        add("F015","functional","findPrice: Networks, Prepaid","475.0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Networks",1,"Prepaid"));eq(475.0f,c(x,"findPrice","Networks"));eq(new int[]{10,20,15},sf("BookCatalog","stock")); });
        add("F016","functional","findPrice: Databases, COD","600.0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Databases",1,"COD"));eq(600.0f,c(x,"findPrice","Databases"));eq(new int[]{10,20,15},sf("BookCatalog","stock")); });
        add("F017","functional","findPrice: Java, cod","-1.0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Java",1,"cod"));eq(-1.0f,c(x,"findPrice","Java"));eq(new int[]{10,20,15},sf("BookCatalog","stock")); });
        add("F018","functional","findPrice: java, COD","-1.0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","java",1,"COD"));eq(-1.0f,c(x,"findPrice","java"));eq(new int[]{10,20,15},sf("BookCatalog","stock")); });
        add("F019","functional","findPrice: Unknown, Prepaid","-1.0",false, () -> { Object x=o("OnlineBookstore",o("BookOrder","Unknown",1,"Prepaid"));eq(-1.0f,c(x,"findPrice","Unknown"));eq(new int[]{10,20,15},sf("BookCatalog","stock")); });
        add("F020","functional","dispatchOrder: Java, 2, Prepaid","orderPrice = 760.0; trackingId = BK1000; Java stock = 8",true, () -> { Object ord=o("BookOrder","Java",2,"Prepaid");c(o("OnlineBookstore",ord),"dispatchOrder");eq(760.0,c(ord,"getOrderPrice"));eq("BK1000",c(ord,"getTrackingId"));eq(8,((int[])sf("BookCatalog","stock"))[0]); });
        add("F021","functional","dispatchOrder: Java, 10, COD","orderPrice = 4000.0; trackingId = BK1000; Java stock = 0",false, () -> { Object ord=o("BookOrder","Java",10,"COD");c(o("OnlineBookstore",ord),"dispatchOrder");eq(4000.0,c(ord,"getOrderPrice"));eq("BK1000",c(ord,"getTrackingId"));eq(0,((int[])sf("BookCatalog","stock"))[0]); });
        add("F022","functional","dispatchOrder: Java, 11, COD","orderPrice = -1.0; trackingId = NA; Java stock = 10",false, () -> { Object ord=o("BookOrder","Java",11,"COD");c(o("OnlineBookstore",ord),"dispatchOrder");eq(-1.0,c(ord,"getOrderPrice"));eq("NA",c(ord,"getTrackingId"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F023","functional","dispatchOrder: Java, 2, Card","orderPrice = -1.0; trackingId = NA; Java stock = 8",false, () -> { Object ord=o("BookOrder","Java",2,"Card");c(o("OnlineBookstore",ord),"dispatchOrder");eq(-1.0,c(ord,"getOrderPrice"));eq("NA",c(ord,"getTrackingId"));eq(8,((int[])sf("BookCatalog","stock"))[0]); });
        add("F024","functional","dispatchOrder: java, 1, COD","orderPrice = -1.0; trackingId = NA; Java stock = 10",false, () -> { Object ord=o("BookOrder","java",1,"COD");c(o("OnlineBookstore",ord),"dispatchOrder");eq(-1.0,c(ord,"getOrderPrice"));eq("NA",c(ord,"getTrackingId"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F025","functional","dispatchOrder: Java, 0, COD","orderPrice = -1.0; trackingId = NA; Java stock = 10",false, () -> { Object ord=o("BookOrder","Java",0,"COD");c(o("OnlineBookstore",ord),"dispatchOrder");eq(-1.0,c(ord,"getOrderPrice"));eq("NA",c(ord,"getTrackingId"));eq(10,((int[])sf("BookCatalog","stock"))[0]); });
        add("F026","functional","Tracking IDs across two orders","BK1000, BK1001; counter = 1002",false, () -> { Object a=o("BookOrder","Java",1,"COD"),b=o("BookOrder","Java",1,"COD");eq("BK1000",c(a,"generateTrackingId"));eq("BK1001",c(b,"generateTrackingId"));eq(1002,sf("BookOrder","counter")); });
        add("F027","functional","Failed dispatch does not consume ID","successful order receives BK1000",false, () -> { c(o("OnlineBookstore",o("BookOrder","Missing",1,"COD")),"dispatchOrder");Object b=o("BookOrder","Java",1,"COD");c(o("OnlineBookstore",b),"dispatchOrder");eq("BK1000",c(b,"getTrackingId")); });
        add("F028","functional","Repeated dispatch","price = 760.0; ID = BK1001; Java stock = 6",false, () -> { Object a=o("BookOrder","Java",2,"Prepaid");Object x=o("OnlineBookstore",a);c(x,"dispatchOrder");c(x,"dispatchOrder");eq(760.0,c(a,"getOrderPrice"));eq("BK1001",c(a,"getTrackingId"));eq(6,((int[])sf("BookCatalog","stock"))[0]); });
        add("F029","functional","Order aggregation","same BookOrder reference; title = Java; quantity = 2; mode = COD",false, () -> { Object a=o("BookOrder","Java",2,"COD");same(a,c(o("OnlineBookstore",a),"getOrder"));eq("Java",c(a,"getTitle"));eq(2,c(a,"getQuantity"));eq("COD",c(a,"getPaymentMode")); });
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
