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
        add("S001","structural","Rental superclass","Rental extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Rental").getSuperclass().getName()); });
        add("S002","structural","Rental visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Rental").getModifiers()); });
        add("S003","structural","Rental.member","private Member member",false, () -> { fieldCheck("Rental","member","Member",2); });
        add("S004","structural","Rental.days","private int days",false, () -> { fieldCheck("Rental","days","int",2); });
        add("S005","structural","Rental constructor","public Rental(Member member, int days)",false, () -> { constructorCheck("Rental","Member,int"); });
        add("S006","structural","Rental.getMember signature","public Member getMember()",false, () -> { methodCheck("Rental","getMember","Member","",1); });
        add("S007","structural","Rental.getDays signature","public int getDays()",false, () -> { methodCheck("Rental","getDays","int","",1); });
        add("S008","structural","Rental.validateDays signature","public boolean validateDays()",false, () -> { methodCheck("Rental","validateDays","boolean","",1); });
        add("S009","structural","Rental.calculateFinalAmount signature","public double calculateFinalAmount()",false, () -> { methodCheck("Rental","calculateFinalAmount","double","",1); });
        add("S010","structural","Rental exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Rental",2,4,1); });
        add("S011","structural","Member superclass","Member extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Member").getSuperclass().getName()); });
        add("S012","structural","Member visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Member").getModifiers()); });
        add("S013","structural","Member.memberIds","public static String[] memberIds",false, () -> { fieldCheck("Member","memberIds","java.lang.String[]",9); });
        add("S014","structural","Member.spending","public static int[] spending",false, () -> { fieldCheck("Member","spending","int[]",9); });
        add("S015","structural","Member.memberId","private String memberId",false, () -> { fieldCheck("Member","memberId","java.lang.String",2); });
        add("S016","structural","Member.name","private String name",false, () -> { fieldCheck("Member","name","java.lang.String",2); });
        add("S017","structural","Member constructor","public Member(String memberId, String name)",false, () -> { constructorCheck("Member","java.lang.String,java.lang.String"); });
        add("S018","structural","Member.getMemberId signature","public String getMemberId()",false, () -> { methodCheck("Member","getMemberId","java.lang.String","",1); });
        add("S019","structural","Member.getName signature","public String getName()",false, () -> { methodCheck("Member","getName","java.lang.String","",1); });
        add("S020","structural","Member.upgradeMember signature","public void upgradeMember(float rentalAmount)",false, () -> { methodCheck("Member","upgradeMember","void","float",1); });
        add("S021","structural","Member.calculateDiscount signature","public float calculateDiscount(float rentalAmount)",false, () -> { methodCheck("Member","calculateDiscount","float","float",1); });
        add("S022","structural","Member exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Member",4,4,1); });
        add("S023","structural","EquipmentHire superclass","EquipmentHire extends Rental",true, () -> { eq("Rental",type("EquipmentHire").getSuperclass().getName()); });
        add("S024","structural","EquipmentHire visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("EquipmentHire").getModifiers()); });
        add("S025","structural","EquipmentHire.equipmentName","private String equipmentName",false, () -> { fieldCheck("EquipmentHire","equipmentName","java.lang.String",2); });
        add("S026","structural","EquipmentHire constructor","public EquipmentHire(Member member, int days, String equipmentName)",false, () -> { constructorCheck("EquipmentHire","Member,int,java.lang.String"); });
        add("S027","structural","EquipmentHire.calculateFinalAmount signature","public double calculateFinalAmount()",false, () -> { methodCheck("EquipmentHire","calculateFinalAmount","double","",1); });
        add("S028","structural","EquipmentHire exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("EquipmentHire",1,1,1); });
        add("S029","structural","EquipmentRates superclass","EquipmentRates extends java.lang.Object",true, () -> { eq("java.lang.Object",type("EquipmentRates").getSuperclass().getName()); });
        add("S030","structural","EquipmentRates visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("EquipmentRates").getModifiers()); });
        add("S031","structural","EquipmentRates.equipmentNames","private static String[] equipmentNames",false, () -> { fieldCheck("EquipmentRates","equipmentNames","java.lang.String[]",10); });
        add("S032","structural","EquipmentRates.dailyRates","private static int[] dailyRates",false, () -> { fieldCheck("EquipmentRates","dailyRates","int[]",10); });
        add("S033","structural","EquipmentRates constructor","public EquipmentRates()",false, () -> { constructorCheck("EquipmentRates",""); });
        add("S034","structural","EquipmentRates.identifyDailyRate signature","public static int identifyDailyRate(String equipmentName)",false, () -> { methodCheck("EquipmentRates","identifyDailyRate","int","java.lang.String",9); });
        add("S035","structural","EquipmentRates exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("EquipmentRates",2,1,1); });
        add("F001","functional","identifyDailyRate: Camera","800",true, () -> { eq(800,s("EquipmentRates","identifyDailyRate",(Object)"Camera")); });
        add("F002","functional","identifyDailyRate: camera","800",false, () -> { eq(800,s("EquipmentRates","identifyDailyRate",(Object)"camera")); });
        add("F003","functional","identifyDailyRate: PROJECTOR","1200",false, () -> { eq(1200,s("EquipmentRates","identifyDailyRate",(Object)"PROJECTOR")); });
        add("F004","functional","identifyDailyRate: Speaker","500",false, () -> { eq(500,s("EquipmentRates","identifyDailyRate",(Object)"Speaker")); });
        add("F005","functional","identifyDailyRate: Drone","-1",false, () -> { eq(-1,s("EquipmentRates","identifyDailyRate",(Object)"Drone")); });
        add("F006","functional","identifyDailyRate: None","-1",false, () -> { eq(-1,s("EquipmentRates","identifyDailyRate",(Object)null)); });
        add("F007","functional","upgradeMember: 1051R, amount 4654","memberId = 1051R; spending unchanged",false, () -> { Object x=o("Member","1051R","Asha");c(x,"upgradeMember",4654.0f);eq("1051R",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F008","functional","calculateDiscount: 1051R, amount 4654","discount = 465.4; memberId = 1051R",false, () -> { Object x=o("Member","1051R","Asha");eq(465.4f,c(x,"calculateDiscount",4654.0f));eq("1051R",c(x,"getMemberId")); });
        add("F009","functional","upgradeMember: 1051R, amount 4655","memberId = 1051P; spending unchanged",false, () -> { Object x=o("Member","1051R","Asha");c(x,"upgradeMember",4655.0f);eq("1051P",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F010","functional","calculateDiscount: 1051R, amount 4655","discount = 698.25; memberId = 1051P",false, () -> { Object x=o("Member","1051R","Asha");eq(698.25f,c(x,"calculateDiscount",4655.0f));eq("1051P",c(x,"getMemberId")); });
        add("F011","functional","upgradeMember: 2019R, amount 899","memberId = 2019R; spending unchanged",false, () -> { Object x=o("Member","2019R","Asha");c(x,"upgradeMember",899.0f);eq("2019R",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F012","functional","calculateDiscount: 2019R, amount 899","discount = 89.9; memberId = 2019R",false, () -> { Object x=o("Member","2019R","Asha");eq(89.9f,c(x,"calculateDiscount",899.0f));eq("2019R",c(x,"getMemberId")); });
        add("F013","functional","upgradeMember: 2019R, amount 900","memberId = 2019P; spending unchanged",false, () -> { Object x=o("Member","2019R","Asha");c(x,"upgradeMember",900.0f);eq("2019P",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F014","functional","calculateDiscount: 2019R, amount 900","discount = 135; memberId = 2019P",true, () -> { Object x=o("Member","2019R","Asha");eq(135f,c(x,"calculateDiscount",900.0f));eq("2019P",c(x,"getMemberId")); });
        add("F015","functional","upgradeMember: 1001P, amount 800","memberId = 1001P; spending unchanged",false, () -> { Object x=o("Member","1001P","Asha");c(x,"upgradeMember",800.0f);eq("1001P",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F016","functional","calculateDiscount: 1001P, amount 800","discount = 120; memberId = 1001P",false, () -> { Object x=o("Member","1001P","Asha");eq(120f,c(x,"calculateDiscount",800.0f));eq("1001P",c(x,"getMemberId")); });
        add("F017","functional","upgradeMember: 9999R, amount 800","memberId = 9999R; spending unchanged",false, () -> { Object x=o("Member","9999R","Asha");c(x,"upgradeMember",800.0f);eq("9999R",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F018","functional","calculateDiscount: 9999R, amount 800","discount = -1; memberId = 9999R",false, () -> { Object x=o("Member","9999R","Asha");eq(-1f,c(x,"calculateDiscount",800.0f));eq("9999R",c(x,"getMemberId")); });
        add("F019","functional","upgradeMember: 1051r, amount 800","memberId = 1051r; spending unchanged",false, () -> { Object x=o("Member","1051r","Asha");c(x,"upgradeMember",800.0f);eq("1051r",c(x,"getMemberId"));eq(new int[]{2050,5345,6896,9100},sf("Member","spending")); });
        add("F020","functional","calculateDiscount: 1051r, amount 800","discount = -1; memberId = 1051r",false, () -> { Object x=o("Member","1051r","Asha");eq(-1f,c(x,"calculateDiscount",800.0f));eq("1051r",c(x,"getMemberId")); });
        add("F021","functional","Final hire: 1 days, Camera, 1051R","amount = 720.0; spending[1] = 6065",true, () -> { Object x=o("EquipmentHire",o("Member","1051R","Asha"),1,"Camera");eq(720.0,c(x,"calculateFinalAmount"));eq(6065,((int[])sf("Member","spending"))[1]); });
        add("F022","functional","Final hire: 2 days, Projector, 1001P","amount = 2040.0; spending[0] = 4090",false, () -> { Object x=o("EquipmentHire",o("Member","1001P","Asha"),2,"Projector");eq(2040.0,c(x,"calculateFinalAmount"));eq(4090,((int[])sf("Member","spending"))[0]); });
        add("F023","functional","Final hire: 1 days, Projector, 2019R","amount = 1020.0; spending[3] = 10120",false, () -> { Object x=o("EquipmentHire",o("Member","2019R","Asha"),1,"Projector");eq(1020.0,c(x,"calculateFinalAmount"));eq(10120,((int[])sf("Member","spending"))[3]); });
        add("F024","functional","Final hire: 30 days, Speaker, 1051R","amount = 12750.0; spending[1] = 18095",false, () -> { Object x=o("EquipmentHire",o("Member","1051R","Asha"),30,"Speaker");eq(12750.0,c(x,"calculateFinalAmount"));eq(18095,((int[])sf("Member","spending"))[1]); });
        add("F025","functional","Final hire: 0 days, Camera, 1051R","amount = -1.0; spending[1] = 5345",false, () -> { Object x=o("EquipmentHire",o("Member","1051R","Asha"),0,"Camera");eq(-1.0,c(x,"calculateFinalAmount"));eq(5345,((int[])sf("Member","spending"))[1]); });
        add("F026","functional","Final hire: 31 days, Camera, 1051R","amount = -1.0; spending[1] = 5345",false, () -> { Object x=o("EquipmentHire",o("Member","1051R","Asha"),31,"Camera");eq(-1.0,c(x,"calculateFinalAmount"));eq(5345,((int[])sf("Member","spending"))[1]); });
        add("F027","functional","Final hire: -1 days, Camera, 1051R","amount = -1.0; spending[1] = 5345",false, () -> { Object x=o("EquipmentHire",o("Member","1051R","Asha"),-1,"Camera");eq(-1.0,c(x,"calculateFinalAmount"));eq(5345,((int[])sf("Member","spending"))[1]); });
        add("F028","functional","Final hire: 1 days, Drone, 1051R","amount = -1.0; spending[1] = 5345",false, () -> { Object x=o("EquipmentHire",o("Member","1051R","Asha"),1,"Drone");eq(-1.0,c(x,"calculateFinalAmount"));eq(5345,((int[])sf("Member","spending"))[1]); });
        add("F029","functional","Final hire: 1 days, Camera, 9999R","amount = -1.0; spending[1] = 5345",false, () -> { Object x=o("EquipmentHire",o("Member","9999R","Asha"),1,"Camera");eq(-1.0,c(x,"calculateFinalAmount"));eq(5345,((int[])sf("Member","spending"))[1]); });
        add("F030","functional","Null member","amount = -1.0",false, () -> { eq(-1.0,c(o("EquipmentHire",null,1,"Camera"),"calculateFinalAmount")); });
        add("F031","functional","Aggregation and constructor getters","same Member reference; days = 2; name = Asha",false, () -> { Object m=o("Member","1001P","Asha");Object x=o("EquipmentHire",m,2,"Camera");same(m,c(x,"getMember"));eq(2,c(x,"getDays"));eq("Asha",c(m,"getName")); });
        add("F032","functional","Upgrade updates shared ID entry","memberIds[3] = 2019P",false, () -> { Object m=o("Member","2019R","Asha");c(m,"upgradeMember",900.0f);eq("2019P",((String[])sf("Member","memberIds"))[3]); });
        add("F033","functional","Two hires share spending","amounts = 720.0, 720.0; spending[1] = 6785",false, () -> { Object m=o("Member","1051R","Asha");Object x=o("EquipmentHire",m,1,"Camera");eq(720.0,c(x,"calculateFinalAmount"));eq(720.0,c(x,"calculateFinalAmount"));eq(6785,((int[])sf("Member","spending"))[1]); });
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
