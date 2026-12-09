import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Hosted mode only. The local launcher has no GitHub or network dependency. */
final class GitHubLogin extends PracticeServer {
    record Session(String id,String name,String csrf,long expires) {
        Map<String,Object> profile(){return map("id",id,"name",name);}
    }
    record Pending(String verifier,long expires){}
    final String origin,authority;
    private final String clientId,secret;
    private final URI tokenUrl,userUrl;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final Map<String,Pending> pending=new ConcurrentHashMap<>();
    private final Map<String,Session> sessions=new ConcurrentHashMap<>();
    private final SecureRandom random=new SecureRandom();

    static GitHubLogin fromEnvironment(){
        return new GitHubLogin(System.getenv("PUBLIC_ORIGIN"),System.getenv("GITHUB_CLIENT_ID"),System.getenv("GITHUB_CLIENT_SECRET"),
            URI.create("https://github.com/login/oauth/access_token"),URI.create("https://api.github.com/user"));
    }
    GitHubLogin(String origin,String id,String secret,URI tokenUrl,URI userUrl){
        if(origin==null||id==null||secret==null||id.isBlank()||secret.isBlank())
            throw new IllegalArgumentException("Set PUBLIC_ORIGIN, GITHUB_CLIENT_ID and GITHUB_CLIENT_SECRET for hosted mode.");
        URI uri=URI.create(origin);
        if(!"https".equals(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null||!origin.equals("https://"+uri.getAuthority()))
            throw new IllegalArgumentException("PUBLIC_ORIGIN must be the HTTPS site address without a trailing slash.");
        this.origin=origin;this.authority=uri.getAuthority();this.clientId=id;this.secret=secret;this.tokenUrl=tokenUrl;this.userUrl=userUrl;
    }
    private String nonce(){
        byte[] bytes=new byte[32];random.nextBytes(bytes);return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
    private static String encode(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8);}
    private static String cookie(HttpExchange ex,String name){
        for(String line:ex.getRequestHeaders().getOrDefault("Cookie",List.of()))
            for(String field:line.split(";"))if(field.trim().startsWith(name+"="))return field.trim().substring(name.length()+1);
        return "";
    }
    private static void cookie(HttpExchange ex,String name,String value,int seconds){
        ex.getResponseHeaders().add("Set-Cookie",name+"="+value+"; Path=/; HttpOnly; Secure; SameSite=Lax; Max-Age="+seconds);
    }
    static void redirect(HttpExchange ex,String url)throws IOException{
        ex.getResponseHeaders().set("Location",url);ex.getResponseHeaders().set("Cache-Control","no-store");
        ex.getResponseHeaders().set("Referrer-Policy","no-referrer");ex.sendResponseHeaders(303,-1);ex.close();
    }
    Session session(HttpExchange ex){
        String key=cookie(ex,"__Host-practice");Session s=sessions.get(key);
        if(s!=null&&s.expires()<=System.currentTimeMillis()){sessions.remove(key);return null;}return s;
    }
    private Map<String,Object> github(HttpRequest request)throws Exception{
        HttpResponse<String> response=client.send(request,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=200)throw new IOException("GitHub sign-in failed.");
        return obj(Json.parse(response.body()));
    }
    boolean handle(HttpExchange ex,String path,String method,Map<String,String> q)throws Exception{
        if(path.equals("/login")&&method.equals("GET")){
            if(session(ex)!=null){redirect(ex,"/");return true;}
            String page=Files.readString(ROOT.resolve("web/login.html"));
            if("retry".equals(q.get("error")))page=page.replace("<!--notice-->","<p role=\"alert\">Sign-in was cancelled or expired. You can try again.</p>");
            send(ex,200,"text/html; charset=utf-8",page.getBytes(StandardCharsets.UTF_8));return true;
        }
        if(path.equals("/auth/github")&&method.equals("GET")){
            long now=System.currentTimeMillis();
            pending.values().removeIf(p->p.expires()<=now);sessions.values().removeIf(s->s.expires()<=now);
            require(pending.size()<4096,429,"Too many pending sign-ins. Try again later.");
            String state=nonce(),verifier=nonce();
            String challenge=Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.US_ASCII)));
            pending.put(state,new Pending(verifier,now+600000));cookie(ex,"__Host-practice-state",state,600);
            redirect(ex,"https://github.com/login/oauth/authorize?client_id="+encode(clientId)+"&redirect_uri="+encode(origin+"/auth/callback")+
                "&state="+state+"&code_challenge_method=S256&code_challenge="+challenge);return true;
        }
        if(path.equals("/auth/callback")&&method.equals("GET")){
            String state=cookie(ex,"__Host-practice-state");cookie(ex,"__Host-practice-state","",0);
            Pending flow=state.equals(q.get("state"))?pending.remove(state):null;
            if(flow==null||flow.expires()<=System.currentTimeMillis()||q.getOrDefault("code","").isBlank()){redirect(ex,"/login?error=retry");return true;}
            try{
                String form="client_id="+encode(clientId)+"&client_secret="+encode(secret)+"&code="+encode(q.get("code"))+
                    "&redirect_uri="+encode(origin+"/auth/callback")+"&code_verifier="+encode(flow.verifier());
                var token=github(HttpRequest.newBuilder(tokenUrl).timeout(Duration.ofSeconds(12)).header("Accept","application/json")
                    .header("Content-Type","application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form)).build());
                if(!(token.get("access_token") instanceof String access)||access.isBlank())throw new IOException();
                var user=github(HttpRequest.newBuilder(userUrl).timeout(Duration.ofSeconds(12)).header("User-Agent","MockPrac")
                    .header("Accept","application/vnd.github+json").header("Authorization","Bearer "+access).GET().build());
                String id=str(user.get("id")),name=str(user.get("login"));
                if(!id.matches("[1-9][0-9]{0,18}")||name.isBlank())throw new IOException();
                String ticket=nonce();sessions.remove(cookie(ex,"__Host-practice"));
                sessions.put(ticket,new Session("gh-"+id,name,nonce(),System.currentTimeMillis()+86400000));
                cookie(ex,"__Host-practice",ticket,86400);redirect(ex,"/");
            }catch(IOException|IllegalArgumentException e){redirect(ex,"/login?error=retry");}
            return true;
        }
        if(path.equals("/auth/logout")){
            require(method.equals("POST")&&origin.equals(ex.getRequestHeaders().getFirst("Origin")),403,"Use the sign-out button.");
            sessions.remove(cookie(ex,"__Host-practice"));cookie(ex,"__Host-practice","",0);redirect(ex,"/login");return true;
        }
        return false;
    }

    void sql(HttpExchange ex,Session session,String method,Map<String,String> query)throws IOException{
        Path dir=DATA.resolve(session.id()).resolve("sql");
        synchronized(STORE_LOCK){
            if(method.equals("GET")){
                Map<String,Object> all=new LinkedHashMap<>();
                if(Files.isDirectory(dir))try(var files=Files.newDirectoryStream(dir,"*.json")){
                    for(Path file:files)all.put(file.getFileName().toString().replace(".json",""),readJson(file));
                }
                json(ex,200,all);return;
            }
            require(method.equals("PUT"),405,"Method not allowed.");
            String slot=query.getOrDefault("slot","");
            require(slot.matches("(academy|marina|festival|library|rail|museum|studio|clinic|freight|observatory|housing|gift-shop|gift-mock|pizza-corner|independent-subqueries|correlated-subqueries)-(set|practice)|(self-joins|outer-joins)-practice"),400,"Unknown attempt.");
            var b=body(ex);require(b.get("attempt") instanceof Map,400,"Missing attempt.");
            Path file=dir.resolve(slot+".json");long version=Files.exists(file)?((Number)obj(readJson(file)).get("version")).longValue():0;
            require(Objects.equals(b.get("version"),version),409,"This attempt changed on another device. Reload to use the latest saved version.");
            save(file,map("version",version+1,"attempt",b.get("attempt")));json(ex,200,map("version",version+1));
        }
    }
}
