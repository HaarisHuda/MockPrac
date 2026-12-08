import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.*;

/** Local-only, dependency-free practice server. Student code runs in child JVMs. */
public class PracticeServer {
    static final Path ROOT=Paths.get(System.getProperty("practice.home",".")).toAbsolutePath().normalize();
    static final Path DATA=ROOT.resolve("data");
    static final Object STORE_LOCK=new Object();
    static final Semaphore JUDGE=new Semaphore(1);
    static final String TOKEN=UUID.randomUUID().toString();
    static final Map<String,Map<String,Object>> PROBLEMS=new LinkedHashMap<>();
    static GitHubLogin login;
    static int port=8765;
    @SuppressWarnings("unchecked") static Map<String,Object> obj(Object x){return (Map<String,Object>)x;}
    @SuppressWarnings("unchecked") static List<Object> arr(Object x){return (List<Object>)x;}
    static String str(Object x){return x==null?"":x.toString();}
    static Map<String,Object> map(Object... kv){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<kv.length;i+=2)m.put((String)kv[i],kv[i+1]);return m;}
    static class Bad extends RuntimeException {int status;Bad(int s,String message){super(message);status=s;}}
    static void require(boolean condition,int code,String message){if(!condition)throw new Bad(code,message);}
    static Object readJson(Path p)throws IOException{return Json.parse(Files.readString(p));}
    static void save(Path p,Object value)throws IOException{
        Files.createDirectories(p.getParent());Path temp=Files.createTempFile(p.getParent(),"save-",".tmp");
        try{Files.writeString(temp,Json.stringify(value));try{Files.move(temp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}catch(AtomicMoveNotSupportedException ex){Files.move(temp,p,StandardCopyOption.REPLACE_EXISTING);}}finally{Files.deleteIfExists(temp);}
    }
    static List<Object> profiles()throws IOException{return arr(readJson(DATA.resolve("profiles.json")));}
    static void checkProfile(String id)throws IOException{
        if(login!=null){require(id!=null&&id.matches("gh-[1-9][0-9]{0,18}"),403,"Invalid account.");return;}
        require(profiles().stream().anyMatch(p->str(obj(p).get("id")).equals(id)),404,"Profile not found.");
    }
    static String owner(GitHubLogin.Session session,String requested){
        if(session==null)return requested;
        require(session.id().equals(requested),403,"This profile belongs to another account.");return session.id();
    }
    static Map<String,Object> problem(String id){Map<String,Object> p=PROBLEMS.get(id);require(p!=null,404,"Problem not found.");return p;}
    static Map<String,Object> editableDefaults(Map<String,Object> p){Map<String,Object> files=new LinkedHashMap<>();for(Object f:arr(p.get("files")))if(Boolean.TRUE.equals(obj(f).get("editable")))files.put(str(obj(f).get("name")),obj(f).get("content"));return files;}
    static Map<String,Object> validateFiles(Map<String,Object> p,Object input){
        require(input instanceof Map,400,"Expected Java files.");Map<String,Object> supplied=obj(input),defaults=editableDefaults(p),result=new LinkedHashMap<>();
        require(supplied.keySet().equals(defaults.keySet()),400,"Supply exactly the editable Java files for this problem. Tester.java and supplied files are restored by the server.");
        for(String name:defaults.keySet()){Object value=supplied.get(name);require(value instanceof String&&((String)value).length()<=100000,400,"Each Java file must contain at most 100,000 characters.");result.put(name,value);}
        return result;
    }
    static Path statePath(String profile,String id){return DATA.resolve(profile).resolve(id+".json");}
    static Map<String,Object> state(String profile,String id)throws IOException{
        checkProfile(profile);Map<String,Object> p=problem(id);Path path=statePath(profile,id);
        return Files.exists(path)?obj(readJson(path)):map("files",editableDefaults(p),"history",new ArrayList<>(),"solved",false);
    }
    static Map<String,String> query(HttpExchange ex){Map<String,String> q=new HashMap<>();String raw=ex.getRequestURI().getRawQuery();if(raw!=null)for(String pair:raw.split("&")){String[] v=pair.split("=",2);q.put(URLDecoder.decode(v[0],StandardCharsets.UTF_8),v.length==2?URLDecoder.decode(v[1],StandardCharsets.UTF_8):"");}return q;}
    static Map<String,Object> body(HttpExchange ex)throws IOException{
        byte[] bytes=ex.getRequestBody().readNBytes(600001);require(bytes.length<=600000,413,"Request is too large.");
        try{Object parsed=Json.parse(new String(bytes,StandardCharsets.UTF_8));require(parsed instanceof Map,400,"Expected a JSON object.");return obj(parsed);}catch(IllegalArgumentException e){throw new Bad(400,"Invalid JSON request.");}
    }
    static void send(HttpExchange ex,int code,String type,byte[] bytes)throws IOException{
        ex.getResponseHeaders().set("Content-Type",type);ex.getResponseHeaders().set("Cache-Control","no-store");ex.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        ex.getResponseHeaders().set("Content-Security-Policy","default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'");
        ex.sendResponseHeaders(code,bytes.length);try(OutputStream out=ex.getResponseBody()){out.write(bytes);}
    }
    static void json(HttpExchange ex,int code,Object data)throws IOException{send(ex,code,"application/json; charset=utf-8",Json.stringify(data).getBytes(StandardCharsets.UTF_8));}
    static void route(HttpExchange ex)throws IOException{
        try{
            String host=ex.getRequestHeaders().getFirst("Host");
            require(login==null?(("localhost:"+port).equals(host)||("127.0.0.1:"+port).equals(host)):login.authority.equalsIgnoreCase(host),403,"Use the configured app address.");
            String method=ex.getRequestMethod(),path=ex.getRequestURI().getPath();Map<String,String> q=query(ex);
            GitHubLogin.Session session=null;
            if(login!=null){
                if(login.handle(ex,path,method,q))return;
                session=login.session(ex);
                if(session==null){
                    if(path.startsWith("/api/")||!method.equals("GET"))throw new Bad(401,"Sign in with GitHub.");
                    GitHubLogin.redirect(ex,"/login");return;
                }
            }
            if(!method.equals("GET")){
                String origin=ex.getRequestHeaders().getFirst("Origin");
                require(login==null?(origin==null||origin.equals("http://localhost:"+port)||origin.equals("http://127.0.0.1:"+port)):login.origin.equals(origin),403,"Cross-origin requests are not allowed.");
                require((session==null?TOKEN:session.csrf()).equals(ex.getRequestHeaders().getFirst("X-Practice-Token")),403,"Reload the app before saving or running.");
            }
            if(path.equals("/api/session")&&method.equals("GET")){json(ex,200,map("token",session==null?TOKEN:session.csrf(),"java",System.getProperty("java.version"),"account",session==null?null:session.profile()));return;}
            if(path.equals("/api/sql/run") && method.equals("POST")){
                var request=body(ex);
                require(JUDGE.tryAcquire(),409,"Another submission is running. Try again when it finishes.");
                try {json(ex,200,SqlJudge.submit(request));} finally {JUDGE.release();}
                return;
            }
            if(path.equals("/api/sql")&&session!=null){login.sql(ex,session,method,q);return;}
            if(path.equals("/api/problems")&&method.equals("GET")){json(ex,200,readJson(ROOT.resolve("problems/index.json")));return;}
            if(path.equals("/api/problem")&&method.equals("GET")){json(ex,200,problem(q.get("id")));return;}
            if(path.equals("/api/diagram")&&method.equals("GET")){String id=str(problem(q.get("id")).get("id"));send(ex,200,"image/svg+xml",Files.readAllBytes(ROOT.resolve("problems").resolve(id).resolve("diagram.svg")));return;}
            if(path.equals("/api/profiles")){
                if(session!=null){require(method.equals("GET"),405,"Your profile comes from GitHub.");json(ex,200,List.of(session.profile()));return;}
                synchronized(STORE_LOCK){
                    if(method.equals("GET")){json(ex,200,profiles());return;}
                    if(method.equals("POST")){String name=str(body(ex).get("name")).trim();require(!name.isEmpty()&&name.length()<=40,400,"Profile names need 1–40 characters.");List<Object> ps=profiles();require(ps.size()<50,400,"At most 50 local profiles are supported.");Map<String,Object> p=map("id",UUID.randomUUID().toString(),"name",name);ps.add(p);save(DATA.resolve("profiles.json"),ps);json(ex,200,p);return;}
                }
            }
            if(path.equals("/api/state")){
                synchronized(STORE_LOCK){
                    if(method.equals("GET")){json(ex,200,state(owner(session,q.get("profile")),q.get("id")));return;}
                    if(method.equals("PUT")){Map<String,Object> b=body(ex);String profile=owner(session,str(b.get("profile"))),id=str(b.get("problem"));Map<String,Object> st=state(profile,id);st.put("files",validateFiles(problem(id),b.get("files")));save(statePath(profile,id),st);json(ex,200,map("saved",true));return;}
                }
            }
            if(path.equals("/api/progress")&&method.equals("GET")){
                synchronized(STORE_LOCK){String profile=owner(session,q.get("profile"));checkProfile(profile);Map<String,Object> progress=new LinkedHashMap<>();for(String id:PROBLEMS.keySet()){Path p=statePath(profile,id);if(Files.exists(p)){Map<String,Object> st=obj(readJson(p));progress.put(id,map("solved",st.get("solved"),"attempts",arr(st.get("history")).size(),"draft",!obj(st.get("files")).equals(editableDefaults(problem(id)))));}}json(ex,200,progress);return;}
            }
            if(path.equals("/api/run")&&method.equals("POST")){
                Map<String,Object> b=body(ex);String profile=owner(session,str(b.get("profile"))),id=str(b.get("problem")),mode=str(b.get("mode"));
                synchronized(STORE_LOCK){checkProfile(profile);}Map<String,Object> p=problem(id),files=validateFiles(p,b.get("files"));require(mode.equals("all")||mode.equals("samples"),400,"Choose samples or all tests.");
                require(JUDGE.tryAcquire(),409,"Another submission is running. Try again when it finishes.");
                try{
                    Map<String,Object> result=login==null?judge(p,files,mode):HostedJudge.run(p,files,mode);
                    synchronized(STORE_LOCK){Map<String,Object> st=state(profile,id);List<Object> history=arr(st.get("history"));Map<String,Object> attempt=new LinkedHashMap<>(result);attempt.put("files",files);history.add(0,attempt);while(history.size()>30)history.remove(history.size()-1);st.put("history",history);if(mode.equals("all")&&result.get("status").equals("passed"))st.put("solved",true);save(statePath(profile,id),st);}
                    json(ex,200,result);return;
                }finally{JUDGE.release();}
            }
            if(path.equals("/api/export")&&method.equals("POST")){
                Map<String,Object> b=body(ex),p=problem(str(b.get("problem"))),files=validateFiles(p,b.get("files"));ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(ZipOutputStream zip=new ZipOutputStream(bytes)){
                    for(Object item:arr(p.get("files"))){Map<String,Object> f=obj(item);String name=str(f.get("name"));zip.putNextEntry(new ZipEntry(name));zip.write(str(files.getOrDefault(name,f.get("content"))).getBytes(StandardCharsets.UTF_8));zip.closeEntry();}
                    zip.putNextEntry(new ZipEntry("RUN.txt"));zip.write("Requires JDK 17 or newer.\nOpen a terminal in this folder:\njavac -encoding UTF-8 *.java\njava Tester all\n\nRun Samples: java Tester samples\n".getBytes(StandardCharsets.UTF_8));zip.closeEntry();
                }
                ex.getResponseHeaders().set("Content-Disposition","attachment; filename=\""+p.get("id")+".zip\"");send(ex,200,"application/zip",bytes.toByteArray());return;
            }
            require(method.equals("GET"),405,"Method not allowed.");
            String file=switch(path){case "/" -> "index.html";case "/sql/" -> "sql/index.html";default -> path.substring(1);};
            require(Set.of("index.html","app.js","style.css","layout.css","layout.js","sql/index.html","sql/practice.js","sql/editor.js","sql/sql.css",
                    "sql/lab.css","sql/sets.json").contains(file),404,"Not found.");
            String type=switch(file.substring(file.lastIndexOf('.')+1)){
                case "js" -> "text/javascript"; case "css" -> "text/css"; case "json" -> "application/json";
                case "txt" -> "text/plain"; default -> "text/html";
            };
            byte[] bytes=Files.readAllBytes(ROOT.resolve("web").resolve(file));
            if(session!=null&&file.equals("sql/index.html"))
                bytes=new String(bytes,StandardCharsets.UTF_8).replace("<body>","<body data-hosted=\"true\">").getBytes(StandardCharsets.UTF_8);
            send(ex,200,type+"; charset=utf-8",bytes);
        }catch(Bad e){json(ex,e.status,map("error",e.getMessage()));}
        catch(Exception e){System.err.println("Request failed: "+e.getClass().getSimpleName());json(ex,500,map("error","The local server could not complete this request. Your saved work is retained."));}
    }
    static String executable(String name){String suffix=System.getProperty("os.name").toLowerCase().contains("win")?".exe":"";return Paths.get(System.getProperty("java.home"),"bin",name+suffix).toString();}
    static int process(List<String> command,Path work,Path log,int seconds)throws Exception{
        return process(new ProcessBuilder(command).directory(work.toFile()).redirectErrorStream(true),log,seconds);
    }
    static int process(ProcessBuilder builder,Path log,int seconds)throws Exception{
        Process p=builder.redirectOutput(log.toFile()).start();
        long end=System.nanoTime()+TimeUnit.SECONDS.toNanos(seconds);
        try{
            while(!p.waitFor(80,TimeUnit.MILLISECONDS)){
                if(System.nanoTime()>end){p.descendants().forEach(ProcessHandle::destroyForcibly);p.destroyForcibly();p.waitFor(2,TimeUnit.SECONDS);return -100;}
                if(Files.exists(log)&&Files.size(log)>1024*1024){p.descendants().forEach(ProcessHandle::destroyForcibly);p.destroyForcibly();p.waitFor(2,TimeUnit.SECONDS);return -101;}
            }
            return p.exitValue();
        }finally{p.descendants().forEach(ProcessHandle::destroyForcibly);if(p.isAlive())p.destroyForcibly();}
    }
    static Map<String,Object> judge(Map<String,Object> problem,Map<String,Object> submitted,String mode)throws Exception{
        long start=System.nanoTime();Path jobs=ROOT.resolve("tmp/jobs");Files.createDirectories(jobs);Path work=Files.createTempDirectory(jobs,"submission-");
        Map<String,Object> result=map("id",UUID.randomUUID().toString(),"time",Instant.now().toString(),"mode",mode,"status","failed","results",new ArrayList<>());
        try{
            List<String> compile=new ArrayList<>(List.of(executable("javac"),"-J-Xmx192m","-encoding","UTF-8","-proc:none","-d",work.toString()));
            for(Object item:arr(problem.get("files"))){Map<String,Object> f=obj(item);String name=str(f.get("name"));Path file=work.resolve(name);Files.writeString(file,str(submitted.getOrDefault(name,f.get("content"))));compile.add(file.toString());}
            Path compileLog=work.resolve("compile.log");int code=process(compile,work,compileLog,20);
            if(code!=0){
                result.put("status",code==-100?"compile_timeout":"compile_error");
                String diagnostics=Files.exists(compileLog)?Files.readString(compileLog):"";diagnostics=diagnostics.replace(work.toString()+File.separator,"").replace(work.toString(),"");
                result.put("diagnostics",diagnostics.substring(0,Math.min(diagnostics.length(),12000)));return result;
            }
            Path report=work.resolve("verdicts.jsonl");int exit=process(List.of(executable("java"),"-Xmx128m","-XX:MaxMetaspaceSize=128m","-cp",work.toString(),"Tester",mode,report.toString()),work,work.resolve("discarded-output.log"),25);
            Map<String,String> verdicts=new HashMap<>();
            if(Files.exists(report)&&Files.size(report)<200000)for(String line:Files.readAllLines(report))try{Map<String,Object> row=obj(Json.parse(line));String status=str(row.get("status"));if(Set.of("passed","failed","blocked","runtime_error","time_limit").contains(status))verdicts.put(str(row.get("id")),status);}catch(Exception ignored){}
            List<Object> rows=new ArrayList<>();boolean missing=verdicts.containsValue("time_limit");
            for(Object item:arr(problem.get("tests"))){Map<String,Object> test=obj(item);if(mode.equals("samples")&&!Boolean.TRUE.equals(test.get("sample")))continue;Map<String,Object> row=new LinkedHashMap<>(test);String status=verdicts.get(str(test.get("id")));
                if(status==null){status=missing?"blocked":exit==-100?"time_limit":exit==-101?"output_limit":"runtime_error";missing=true;}
                row.put("status",status);rows.add(row);
            }
            result.put("results",rows);result.put("status",!rows.isEmpty()&&rows.stream().allMatch(r->obj(r).get("status").equals("passed"))?"passed":"failed");
            for(String cat:List.of("structural","functional")){long total=rows.stream().filter(r->obj(r).get("category").equals(cat)).count(),passed=rows.stream().filter(r->obj(r).get("category").equals(cat)&&obj(r).get("status").equals("passed")).count();result.put(cat,map("passed",passed,"total",total));}
            return result;
        }finally{
            result.put("durationMs",TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
            // Only delete the unique job directory created by this judge.
            if(work.normalize().startsWith(jobs.normalize()))try(var paths=Files.walk(work)){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())try{Files.deleteIfExists(p);}catch(IOException ignored){}}
        }
    }
    static void loadProblems()throws IOException{
        for(Object p:arr(readJson(ROOT.resolve("problems/index.json")))){String id=str(obj(p).get("id"));PROBLEMS.put(id,obj(readJson(ROOT.resolve("problems").resolve(id).resolve("problem.json"))));}
    }
    public static void main(String[] args)throws Exception{
        if(args.length>0)port=Integer.parseInt(args[0]);Files.createDirectories(DATA);
        if("hosted".equals(System.getProperty("practice.mode")))login=GitHubLogin.fromEnvironment();
        if(login==null&&!Files.exists(DATA.resolve("profiles.json")))save(DATA.resolve("profiles.json"),new ArrayList<>(List.of(map("id","default","name","My practice"))));
        loadProblems();
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",port),0);server.createContext("/",PracticeServer::route);server.setExecutor(Executors.newFixedThreadPool(8));server.start();
        System.out.println("\nOOP Practice Lab is ready: "+(login==null?"http://localhost:"+port:login.origin)+"\nJava "+System.getProperty("java.version")+" | 8 problems | Ctrl+C to stop\n");
    }
    /** Small strict JSON codec for local data. No serialization of exceptions or student output. */
    static class Json {
        String s;int pos;Json(String text){s=text;}
        static Object parse(String text){Json p=new Json(text);Object v=p.value(0);p.ws();if(p.pos!=text.length())throw new IllegalArgumentException();return v;}
        void ws(){while(pos<s.length()&&Character.isWhitespace(s.charAt(pos)))pos++;}
        char next(){if(pos>=s.length())throw new IllegalArgumentException();return s.charAt(pos++);}
        Object value(int depth){if(depth>100)throw new IllegalArgumentException();ws();char c=next();
            if(c=='"')return string();
            if(c=='{'){Map<String,Object> m=new LinkedHashMap<>();ws();if(pos<s.length()&&s.charAt(pos)=='}'){pos++;return m;}do{ws();if(next()!='"')throw new IllegalArgumentException();String key=string();ws();if(next()!=':')throw new IllegalArgumentException();m.put(key,value(depth+1));ws();c=next();if(c=='}')return m;if(c!=',')throw new IllegalArgumentException();}while(true);}
            if(c=='['){List<Object> a=new ArrayList<>();ws();if(pos<s.length()&&s.charAt(pos)==']'){pos++;return a;}do{a.add(value(depth+1));ws();c=next();if(c==']')return a;if(c!=',')throw new IllegalArgumentException();}while(true);}
            pos--;for(String lit:List.of("true","false","null"))if(s.startsWith(lit,pos)){pos+=lit.length();return lit.equals("null")?null:lit.equals("true");}
            int start=pos;while(pos<s.length()&&"-+0123456789.eE".indexOf(s.charAt(pos))>=0)pos++;if(start==pos)throw new IllegalArgumentException();String number=s.substring(start,pos);try{if(number.contains(".")||number.contains("e")||number.contains("E"))return Double.parseDouble(number);return Long.parseLong(number);}catch(NumberFormatException e){throw new IllegalArgumentException();}
        }
        String string(){StringBuilder out=new StringBuilder();while(true){char c=next();if(c=='"')return out.toString();if(c=='\\'){c=next();switch(c){case '"':case '\\':case '/':out.append(c);break;case 'n':out.append('\n');break;case 'r':out.append('\r');break;case 't':out.append('\t');break;case 'b':out.append('\b');break;case 'f':out.append('\f');break;case 'u':if(pos+4>s.length())throw new IllegalArgumentException();out.append((char)Integer.parseInt(s.substring(pos,pos+4),16));pos+=4;break;default:throw new IllegalArgumentException();}}else{if(c<32)throw new IllegalArgumentException();out.append(c);}}}
        static String stringify(Object value){if(value==null)return "null";if(value instanceof String){StringBuilder b=new StringBuilder("\"");for(char c:((String)value).toCharArray())switch(c){case '"':b.append("\\\"");break;case '\\':b.append("\\\\");break;case '\n':b.append("\\n");break;case '\r':b.append("\\r");break;case '\t':b.append("\\t");break;default:if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);}return b.append('"').toString();}if(value instanceof Map){StringJoiner j=new StringJoiner(",","{","}");((Map<?,?>)value).forEach((k,v)->j.add(stringify(k.toString())+":"+stringify(v)));return j.toString();}if(value instanceof Collection){StringJoiner j=new StringJoiner(",","[","]");for(Object v:(Collection<?>)value)j.add(stringify(v));return j.toString();}if(value instanceof Boolean||value instanceof Number)return value.toString();throw new IllegalArgumentException("Unsupported JSON value");}
    }
}
