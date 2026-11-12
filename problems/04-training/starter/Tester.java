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
        add("S001","structural","CourseCatalog superclass","CourseCatalog extends java.lang.Object",true, () -> { eq("java.lang.Object",type("CourseCatalog").getSuperclass().getName()); });
        add("S002","structural","CourseCatalog visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("CourseCatalog").getModifiers()); });
        add("S003","structural","CourseCatalog.codes","public static String[] codes",false, () -> { fieldCheck("CourseCatalog","codes","java.lang.String[]",9); });
        add("S004","structural","CourseCatalog.fees","public static float[] fees",false, () -> { fieldCheck("CourseCatalog","fees","float[]",9); });
        add("S005","structural","CourseCatalog.minimumScores","public static int[] minimumScores",false, () -> { fieldCheck("CourseCatalog","minimumScores","int[]",9); });
        add("S006","structural","CourseCatalog.seats","public static int[] seats",false, () -> { fieldCheck("CourseCatalog","seats","int[]",9); });
        add("S007","structural","CourseCatalog constructor","public CourseCatalog()",false, () -> { constructorCheck("CourseCatalog",""); });
        add("S008","structural","CourseCatalog.findCourseIndex signature","public static int findCourseIndex(String code)",false, () -> { methodCheck("CourseCatalog","findCourseIndex","int","java.lang.String",9); });
        add("S009","structural","CourseCatalog exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("CourseCatalog",4,1,1); });
        add("S010","structural","Learner superclass","Learner extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Learner").getSuperclass().getName()); });
        add("S011","structural","Learner visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Learner").getModifiers()); });
        add("S012","structural","Learner.name","private String name",false, () -> { fieldCheck("Learner","name","java.lang.String",2); });
        add("S013","structural","Learner.age","private int age",false, () -> { fieldCheck("Learner","age","int",2); });
        add("S014","structural","Learner.score","private int score",false, () -> { fieldCheck("Learner","score","int",2); });
        add("S015","structural","Learner constructor","public Learner(String name, int age, int score)",false, () -> { constructorCheck("Learner","java.lang.String,int,int"); });
        add("S016","structural","Learner.getName signature","public String getName()",false, () -> { methodCheck("Learner","getName","java.lang.String","",1); });
        add("S017","structural","Learner.getAge signature","public int getAge()",false, () -> { methodCheck("Learner","getAge","int","",1); });
        add("S018","structural","Learner.getScore signature","public int getScore()",false, () -> { methodCheck("Learner","getScore","int","",1); });
        add("S019","structural","Learner.validateLearner signature","public boolean validateLearner()",false, () -> { methodCheck("Learner","validateLearner","boolean","",1); });
        add("S020","structural","Learner.calculateScholarship signature","public float calculateScholarship(float fee)",false, () -> { methodCheck("Learner","calculateScholarship","float","float",1); });
        add("S021","structural","Learner exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Learner",3,5,1); });
        add("S022","structural","Enrollment superclass","Enrollment extends java.lang.Object",true, () -> { eq("java.lang.Object",type("Enrollment").getSuperclass().getName()); });
        add("S023","structural","Enrollment visibility","public class",false, () -> { eq(java.lang.reflect.Modifier.PUBLIC,type("Enrollment").getModifiers()); });
        add("S024","structural","Enrollment.learner","private Learner learner",false, () -> { fieldCheck("Enrollment","learner","Learner",2); });
        add("S025","structural","Enrollment.courseCode","private String courseCode",false, () -> { fieldCheck("Enrollment","courseCode","java.lang.String",2); });
        add("S026","structural","Enrollment.payableFee","private float payableFee",false, () -> { fieldCheck("Enrollment","payableFee","float",2); });
        add("S027","structural","Enrollment.enrollmentId","private String enrollmentId",false, () -> { fieldCheck("Enrollment","enrollmentId","java.lang.String",2); });
        add("S028","structural","Enrollment.counter","private static int counter",false, () -> { fieldCheck("Enrollment","counter","int",10); });
        add("S029","structural","Enrollment constructor","public Enrollment(Learner learner, String courseCode)",false, () -> { constructorCheck("Enrollment","Learner,java.lang.String"); });
        add("S030","structural","Enrollment.getLearner signature","public Learner getLearner()",false, () -> { methodCheck("Enrollment","getLearner","Learner","",1); });
        add("S031","structural","Enrollment.getPayableFee signature","public float getPayableFee()",false, () -> { methodCheck("Enrollment","getPayableFee","float","",1); });
        add("S032","structural","Enrollment.getEnrollmentId signature","public String getEnrollmentId()",false, () -> { methodCheck("Enrollment","getEnrollmentId","java.lang.String","",1); });
        add("S033","structural","Enrollment.checkEligibility signature","public int checkEligibility()",false, () -> { methodCheck("Enrollment","checkEligibility","int","",1); });
        add("S034","structural","Enrollment.generateEnrollmentId signature","public String generateEnrollmentId()",false, () -> { methodCheck("Enrollment","generateEnrollmentId","java.lang.String","",1); });
        add("S035","structural","Enrollment.enroll signature","public void enroll()",false, () -> { methodCheck("Enrollment","enroll","void","",1); });
        add("S036","structural","Enrollment exact members","Only the declared fields, methods and constructor",false, () -> { exactMembers("Enrollment",5,6,1); });
        add("F001","functional","validateLearner: age 17, score 80","false",false, () -> { eq(false,c(o("Learner","Mira",17,80),"validateLearner")); });
        add("F002","functional","validateLearner: age 18, score 0","true",true, () -> { eq(true,c(o("Learner","Mira",18,0),"validateLearner")); });
        add("F003","functional","validateLearner: age 60, score 100","true",false, () -> { eq(true,c(o("Learner","Mira",60,100),"validateLearner")); });
        add("F004","functional","validateLearner: age 61, score 80","false",false, () -> { eq(false,c(o("Learner","Mira",61,80),"validateLearner")); });
        add("F005","functional","validateLearner: age 25, score -1","false",false, () -> { eq(false,c(o("Learner","Mira",25,-1),"validateLearner")); });
        add("F006","functional","validateLearner: age 25, score 101","false",false, () -> { eq(false,c(o("Learner","Mira",25,101),"validateLearner")); });
        add("F007","functional","validateLearner: age 25, score 75","true",false, () -> { eq(true,c(o("Learner","Mira",25,75),"validateLearner")); });
        add("F008","functional","calculateScholarship: score 0, fee 4000","0.0",false, () -> { eq(0.0f,c(o("Learner","Mira",25,0),"calculateScholarship",4000.0f)); });
        add("F009","functional","calculateScholarship: score 74, fee 4000","0.0",false, () -> { eq(0.0f,c(o("Learner","Mira",25,74),"calculateScholarship",4000.0f)); });
        add("F010","functional","calculateScholarship: score 75, fee 4000","400.0",false, () -> { eq(400.0f,c(o("Learner","Mira",25,75),"calculateScholarship",4000.0f)); });
        add("F011","functional","calculateScholarship: score 89, fee 4000","400.0",false, () -> { eq(400.0f,c(o("Learner","Mira",25,89),"calculateScholarship",4000.0f)); });
        add("F012","functional","calculateScholarship: score 90, fee 4000","800.0",true, () -> { eq(800.0f,c(o("Learner","Mira",25,90),"calculateScholarship",4000.0f)); });
        add("F013","functional","calculateScholarship: score 100, fee 4000","800.0",false, () -> { eq(800.0f,c(o("Learner","Mira",25,100),"calculateScholarship",4000.0f)); });
        add("F014","functional","calculateScholarship: score 101, fee 4000","-1.0",false, () -> { eq(-1.0f,c(o("Learner","Mira",25,101),"calculateScholarship",4000.0f)); });
        add("F015","functional","checkEligibility: J101, age 18, score 49","-1",false, () -> { eq(-1,c(o("Enrollment",o("Learner","Mira",18,49),"J101"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F016","functional","checkEligibility: J101, age 18, score 50","0",false, () -> { eq(0,c(o("Enrollment",o("Learner","Mira",18,50),"J101"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F017","functional","checkEligibility: w201, age 25, score 60","1",false, () -> { eq(1,c(o("Enrollment",o("Learner","Mira",25,60),"w201"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F018","functional","checkEligibility: D301, age 25, score 69","-1",false, () -> { eq(-1,c(o("Enrollment",o("Learner","Mira",25,69),"D301"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F019","functional","checkEligibility: D301, age 25, score 70","2",false, () -> { eq(2,c(o("Enrollment",o("Learner","Mira",25,70),"D301"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F020","functional","checkEligibility: X, age 25, score 99","-1",false, () -> { eq(-1,c(o("Enrollment",o("Learner","Mira",25,99),"X"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F021","functional","checkEligibility: J101, age 61, score 99","-1",false, () -> { eq(-1,c(o("Enrollment",o("Learner","Mira",61,99),"J101"),"checkEligibility"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F022","functional","enroll: J101, score 90","fee = 3200.0; ID = EN501; seats = [1, 3, 1]",true, () -> { Object x=o("Enrollment",o("Learner","Mira",25,90),"J101");c(x,"enroll");eq(3200.0f,c(x,"getPayableFee"));eq("EN501",c(x,"getEnrollmentId"));eq(new int[]{1,3,1},sf("CourseCatalog","seats")); });
        add("F023","functional","enroll: W201, score 75","fee = 5400.0; ID = EN501; seats = [2, 2, 1]",false, () -> { Object x=o("Enrollment",o("Learner","Mira",25,75),"W201");c(x,"enroll");eq(5400.0f,c(x,"getPayableFee"));eq("EN501",c(x,"getEnrollmentId"));eq(new int[]{2,2,1},sf("CourseCatalog","seats")); });
        add("F024","functional","enroll: D301, score 70","fee = 8000.0; ID = EN501; seats = [2, 3, 0]",false, () -> { Object x=o("Enrollment",o("Learner","Mira",25,70),"D301");c(x,"enroll");eq(8000.0f,c(x,"getPayableFee"));eq("EN501",c(x,"getEnrollmentId"));eq(new int[]{2,3,0},sf("CourseCatalog","seats")); });
        add("F025","functional","enroll: J101, score 49","fee = -1.0; ID = NA; seats = [2, 3, 1]",false, () -> { Object x=o("Enrollment",o("Learner","Mira",25,49),"J101");c(x,"enroll");eq(-1.0f,c(x,"getPayableFee"));eq("NA",c(x,"getEnrollmentId"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F026","functional","enroll: X, score 99","fee = -1.0; ID = NA; seats = [2, 3, 1]",false, () -> { Object x=o("Enrollment",o("Learner","Mira",25,99),"X");c(x,"enroll");eq(-1.0f,c(x,"getPayableFee"));eq("NA",c(x,"getEnrollmentId"));eq(new int[]{2,3,1},sf("CourseCatalog","seats")); });
        add("F027","functional","Null learner","eligibility = -1; fee = -1.0; ID = NA",false, () -> { Object x=o("Enrollment",null,"J101");eq(-1,c(x,"checkEligibility"));c(x,"enroll");eq(-1.0f,c(x,"getPayableFee"));eq("NA",c(x,"getEnrollmentId")); });
        add("F028","functional","Last seat and exhausted course","first ID EN501; second fee -1.0; counter 502",false, () -> { Object a=o("Enrollment",o("Learner","A",25,90),"D301"),b=o("Enrollment",o("Learner","B",25,90),"D301");c(a,"enroll");c(b,"enroll");eq("EN501",c(a,"getEnrollmentId"));eq(-1.0f,c(b,"getPayableFee"));eq(502,sf("Enrollment","counter")); });
        add("F029","functional","Direct ID generation","EN501 then EN502",false, () -> { Object a=o("Enrollment",null,"X");eq("EN501",c(a,"generateEnrollmentId"));eq("EN502",c(a,"generateEnrollmentId")); });
        add("F030","functional","Learner aggregation and accessors","same learner; name Mira; age 25; score 90",false, () -> { Object a=o("Learner","Mira",25,90);same(a,c(o("Enrollment",a,"J101"),"getLearner"));eq("Mira",c(a,"getName"));eq(25,c(a,"getAge"));eq(90,c(a,"getScore")); });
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
