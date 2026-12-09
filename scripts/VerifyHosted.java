import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static java.net.http.HttpRequest.BodyPublishers;

/** Uses a loopback OAuth provider and disposable accounts. No real credentials required. */
class VerifyHosted {
    static final String ORIGIN="https://lab.example", PROBLEM="01-workspace";
    static final HttpClient client=HttpClient.newHttpClient();
    static String base,challenge;
    static void check(boolean ok,String description){if(!ok)throw new AssertionError(description);}
    static HttpResponse<String> request(String path,String cookie,String method,String body,String csrf)throws Exception{
        var b=HttpRequest.newBuilder(URI.create(base+path)).header("Host","lab.example").header("Origin",ORIGIN);
        if(!cookie.isEmpty())b.header("Cookie",cookie);
        if(csrf!=null)b.header("X-Practice-Token",csrf);
        return client.send(b.method(method,BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    static String cookie(HttpResponse<?> r,String prefix){
        return r.headers().allValues("Set-Cookie").stream().filter(s->s.startsWith(prefix+"=")).findFirst().orElseThrow().split(";")[0];
    }
    static String signIn(String number)throws Exception{
        var start=request("/auth/github","","GET","",null);
        String state=cookie(start,"__Host-practice-state");
        String url=start.headers().firstValue("location").orElseThrow();
        check(url.startsWith("https://github.com/login/oauth/authorize?"),"GitHub authorization");
        challenge=url.split("code_challenge=")[1];
        String callback="/auth/callback?code="+number+"&state="+state.split("=")[1];
        var done=request(callback,state,"GET","",null);
        check(done.headers().firstValue("location").orElseThrow().equals("/"),"signed in");
        check(request(callback,state,"GET","",null).headers().firstValue("location").orElseThrow().contains("retry"),"one-use state");
        return cookie(done,"__Host-practice");
    }
    static Map<String,Object> parse(String text){return PracticeServer.obj(PracticeServer.Json.parse(text));}
    public static void main(String[] args)throws Exception{
        Path root=Path.of("").toAbsolutePath(),temp=Files.createTempDirectory("mockprac-hosted-test");
        System.setProperty("practice.home",temp.toString());
        Files.createDirectory(temp.resolve("web"));Files.copy(root.resolve("web/login.html"),temp.resolve("web/login.html"));
        var gh=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        gh.createContext("/token",ex->{
            String form=new String(ex.getRequestBody().readAllBytes(),StandardCharsets.UTF_8);
            String verifier=form.split("code_verifier=")[1];
            try{
                String digest=Base64.getUrlEncoder().withoutPadding().encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
                check(digest.equals(challenge),"PKCE verifier");
            }catch(java.security.NoSuchAlgorithmException e){throw new AssertionError(e);}
            String id=form.split("&code=")[1].split("&")[0];PracticeServer.json(ex,200,Map.of("access_token",id));
        });
        gh.createContext("/user",ex->{int id=Integer.parseInt(ex.getRequestHeaders().getFirst("Authorization").substring(7));
            PracticeServer.json(ex,200,Map.of("id",id,"login","student"+id));});
        String upstream="http://127.0.0.1:"+gh.getAddress().getPort();
        PracticeServer.login=new GitHubLogin(ORIGIN,"test-client","test-secret",URI.create(upstream+"/token"),URI.create(upstream+"/user"));
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        base="http://127.0.0.1:"+server.getAddress().getPort();server.createContext("/",PracticeServer::route);
        var p=parse(Files.readString(root.resolve("problems/"+PROBLEM+"/problem.json")));PracticeServer.PROBLEMS.put(PROBLEM,p);
        server.start();gh.start();
        try{
            check(request("/sql/","","GET","",null).statusCode()==303,"SQL sign-in gate");
            check(request("/api/session","","GET","",null).statusCode()==401,"anonymous API");
            check(request("/login","","GET","",null).body().contains("Continue with GitHub"),"login page");
            String a=signIn("21"),b=signIn("32");
            var session=parse(request("/api/session",a,"GET","",null).body());String csrf=(String)session.get("token");
            check(PracticeServer.obj(session.get("account")).get("id").equals("gh-21"),"stable account ID");
            String state="/api/state?profile=gh-21&id="+PROBLEM;
            check(request(state,a,"GET","",null).statusCode()==200 && request(state,b,"GET","",null).statusCode()==403,"Java account boundary");
            var drafts=PracticeServer.editableDefaults(p);String file=drafts.keySet().iterator().next();drafts.put(file,"// learner 21 draft");
            String edit=PracticeServer.Json.stringify(Map.of("profile","gh-21","problem",PROBLEM,"files",drafts));
            String csrfB=(String)parse(request("/api/session",b,"GET","",null).body()).get("token");
            check(request("/api/state",b,"PUT",edit,csrfB).statusCode()==403,"cross-account Java write");
            check(request("/api/state",a,"PUT",edit,csrf).statusCode()==200,"Java draft save");
            check(!request("/api/state?profile=gh-32&id="+PROBLEM,b,"GET","",null).body().contains("learner 21 draft"),"isolated draft");
            check(request("/api/profiles",b,"GET","",null).body().equals("[{\"id\":\"gh-32\",\"name\":\"student32\"}]"),"private profiles");
            String slot="/api/sql?slot=academy-practice", payload="{\"version\":0,\"attempt\":{\"answers\":{\"0\":\"select 1\"}}}";
            check(request(slot,a,"PUT",payload,"invalid").statusCode()==403,"CSRF");
            check(request(slot,a,"PUT",payload,csrf).statusCode()==200,"SQL save");
            for(String set:List.of("library","rail","museum","studio","clinic","freight","observatory","housing","gift-shop","gift-mock","pizza-corner")){
                for(String mode:List.of("practice","set")){
                    check(request("/api/sql?slot="+set+"-"+mode,a,"PUT",payload,csrf).statusCode()==200,"save "+set+" "+mode);
                }
            }
            check(request(slot,a,"PUT",payload,csrf).statusCode()==409,"concurrent SQL conflict");
            for(String topic:List.of("self-joins","outer-joins","independent-subqueries","correlated-subqueries")){
                check(request("/api/sql?slot="+topic+"-practice",a,"PUT",payload,csrf).statusCode()==200,"playlist save "+topic);
            }
            for(String topic:List.of("independent-subqueries","correlated-subqueries")){
                check(request("/api/sql?slot="+topic+"-set",a,"PUT",payload,csrf).statusCode()==200,"timed save "+topic);
            }
            check(request("/api/sql",b,"GET","",null).body().equals("{}"),"SQL account boundary");
            check(request("/api/sql",a,"GET","",null).body().contains("select 1"),"SQL persistence");
            check(request("/auth/logout",a,"POST","",null).statusCode()==303&&request("/api/session",a,"GET","",null).statusCode()==401,"logout");
            String again=signIn("21");
            check(request(state,again,"GET","",null).body().contains("learner 21 draft")&&request("/api/sql",again,"GET","",null).body().contains("select 1"),"both tracks resume on a new session");
            if(Arrays.asList(args).contains("--runner")){
                var files=new LinkedHashMap<String,Object>();
                for(String name:PracticeServer.editableDefaults(p).keySet())files.put(name,Files.readString(root.resolve("solutions/"+PROBLEM+"/"+name)));
                check("passed".equals(HostedJudge.run(p,files,"all").get("status")),"full rootless container submission");
                var sqlJob=SqlJudge.job(Map.of("paper","academy","index",0L,"mode","all","query",
                    "SELECT a.LearnerId,a.LearnerName,a.Proof FROM Learner a WHERE EXISTS (SELECT 1 FROM Learner b WHERE a.LearnerId<>b.LearnerId AND a.LearnerName=b.LearnerName AND a.Proof=b.Proof)"),
                    PracticeServer.arr(PracticeServer.readJson(root.resolve("web/sql/sets.json"))),
                    PracticeServer.obj(PracticeServer.readJson(root.resolve("sql-data/hidden.json"))));
                var checks=PracticeServer.arr(HostedJudge.isolated(sqlJob).get("checks"));
                check(checks.size()>2 && checks.stream().allMatch(Boolean.TRUE::equals),"full HSQLDB container submission");
            }
            System.out.println("Hosted login, callback, two-account isolation, account saves, conflicts and logout passed.");
        }finally{
            server.stop(0);gh.stop(0);
            try(var files=Files.walk(temp)){for(Path f:files.sorted(Comparator.reverseOrder()).toList())Files.delete(f);}
        }
    }
}
