import java.io.*;
import java.math.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.SQLException;
import java.util.*;
import java.util.regex.*;

/** The web process selects trusted fixtures. A memory/time-limited child runs the SQL. */
final class SqlJudge extends PracticeServer {
    private static final Pattern TOKENS=Pattern.compile(
        "--[^\\r\\n]*|//[^\\r\\n]*|/\\*(?s:.*?)\\*/|'(?:''|[^'])*+'|\"(?:\"\"|[^\"])*+\"|[\\w$]+|\\S");
    private static String validationError(String sql) {
        Matcher m=TOKENS.matcher(sql);
        boolean started=false, ended=false;
        while(m.find()){
            String token=m.group();
            if(token.startsWith("--") || token.startsWith("//") || token.startsWith("/*"))continue;
            if(ended)return "Submit one SQL statement at a time.";
            if(!started && !(token.equalsIgnoreCase("SELECT") || token.equalsIgnoreCase("WITH")))
                return "Start your read-only query with SELECT or WITH.";
            started=true;
            if(token.equals(";"))ended=true;
            // These forms can access external resources or encode routine identifiers.
            if(token.equalsIgnoreCase("LOAD_FILE") || token.equalsIgnoreCase("\"LOAD_FILE\"")
                    || token.equals("&") || token.equalsIgnoreCase("INTO"))
                return "The practice judge does not allow " + token + " in a read-only query.";
        }
        return started ? null : "Enter a SELECT or WITH query to run.";
    }

    static Map<String,Object> job(Map<String,Object> request, List<Object> papers, Map<String,Object> hidden) {
        String id=str(request.get("paper")), mode=str(request.get("mode")), query=str(request.get("query"));
        require(Set.of("all","samples").contains(mode) && !query.isBlank() && query.length()<=32000,400,"Enter one query of up to 32,000 characters.");
        var paper=papers.stream().map(PracticeServer::obj).filter(p->id.equals(p.get("id"))).findFirst()
                .orElseThrow(()->new Bad(400,"Unknown SQL set."));
        var questions=arr(paper.get("questions"));
        require(request.get("index") instanceof Long n && n>=0 && n<questions.size(),400,"Unknown SQL question.");
        int index=((Number)request.get("index")).intValue();
        var q=obj(questions.get(index));
        var fixtures=new ArrayList<>(arr(paper.get("fixtures")));
        int samples=fixtures.size();
        var expected=new ArrayList<>(arr(q.get("expected")));
        if(mode.equals("all")){
            var pack=obj(hidden.get(id));
            for(var item:arr(arr(pack.get("tests")).get(index))){
                var test=obj(item);
                fixtures.add(arr(pack.get("fixtures")).get(((Number)test.get("fixture")).intValue()));
                expected.add(test.get("expected"));
            }
        }
        return map("engine","hsql","ddl",paper.get("ddl"),"tables",paper.get("tables"),"query",query,
                "columns",q.get("columns"),"ordered",q.get("ordered"),"samples",samples,"fixtures",fixtures,"expected",expected);
    }

    static Map<String,Object> submit(Map<String,Object> request) throws Exception {
        var job=job(request,arr(readJson(ROOT.resolve("web/sql/sets.json"))),obj(readJson(ROOT.resolve("sql-data/hidden.json"))));
        if(login!=null)return HostedJudge.isolated(job);
        Path work=Files.createTempDirectory("mockprac-sql-");
        Path input=work.resolve("request.json"), output=work.resolve("result.json");
        try {
            Files.writeString(input,Json.stringify(job));
            String cp=ROOT.resolve("build")+File.pathSeparator+ROOT.resolve("lib/hsqldb-2.7.4.jar");
            ProcessBuilder child=new ProcessBuilder(executable("java"),"-Xmx96m","-Dfile.encoding=UTF-8","-cp",cp,"SqlJudge")
                    .directory(work.toFile()).redirectInput(input.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
            int status=process(child,output,12);
            if(status==-100)return map("error","The SQL run exceeded its time limit.");
            require(status==0,503,"HSQLDB could not complete the run. Check that the bundled lib folder is present.");
            return obj(readJson(output));
        } finally {
            Files.deleteIfExists(input); Files.deleteIfExists(output); Files.deleteIfExists(work);
        }
    }

    private static List<String> rowKeys(List<?> rows,boolean ordered) {
        var keys=new ArrayList<String>();
        for(Object row:rows){
            var cells=new ArrayList<Object>();
            for(Object cell:arr(row)){
                if(cell instanceof Number n)cells.add(new BigDecimal(n.toString()).setScale(7,RoundingMode.HALF_UP).stripTrailingZeros());
                else cells.add(cell);
            }
            keys.add(Json.stringify(cells));
        }
        if(!ordered)Collections.sort(keys);
        return keys;
    }

    private static Map<String,Object> preview(HsqlFixture.Table table) {
        var columns=table.columns().stream().limit(12).map(c->c.length()>160?c.substring(0,160)+"…":c).toList();
        boolean clipped=table.truncated()||!columns.equals(table.columns());
        var rows=new ArrayList<List<Object>>();
        int size=0;
        for(var raw:table.rows()){
            if(rows.size()==40 || size>=3000){clipped=true;break;}
            var row=new ArrayList<Object>();
            for(var value:raw.subList(0,columns.size())){
                if(value instanceof String s && s.length()>160){row.add(s.substring(0,160)+"…");clipped=true;}
                else row.add(value);
            }
            rows.add(row);size+=Json.stringify(row).length();
        }
        var result=map("columns",columns,"rows",rows);
        if(clipped)result.put("truncated",true);
        return result;
    }

    static Map<String,Object> evaluate(Map<String,Object> job) throws SQLException {
        var checks=new ArrayList<Boolean>();
        var samples=new ArrayList<Object>();
        var response=map("checks",checks,"sampleOutputs",samples);
        var fixtures=arr(job.get("fixtures"));
        String query=str(job.get("query"));
        String validation=validationError(query);
        if(validation!=null)response.put("message",validation);
        boolean ordered=Boolean.TRUE.equals(job.get("ordered"));
        int count=((Number)job.get("samples")).intValue();
        var names=arr(job.get("columns")).stream().map(Object::toString).map(s->s.toUpperCase(Locale.ROOT)).toList();
        try(var db=new HsqlFixture(arr(job.get("ddl")),arr(job.get("tables")))){
            for(int i=0;i<fixtures.size();i++){
                var expected=arr(arr(job.get("expected")).get(i));
                boolean passed=false;
                Object actual=null;
                if(validation==null){
                    db.load(arr(fixtures.get(i)));
                    try {
                        var table=db.select(query,Math.max(i<count?41:1,expected.size()+1));
                        if(i<count)actual=preview(table);
                        passed=!table.truncated() && table.columns().stream().map(s->s.toUpperCase(Locale.ROOT)).toList().equals(names)
                                && rowKeys(table.rows(),ordered).equals(rowKeys(expected,ordered));
                    }catch(SQLException e){
                        if(i<count){
                            String detail=Objects.toString(e.getMessage(),"Query execution failed.");
                            if(detail.length()>1200)detail=detail.substring(0,1200)+"…";
                            actual=map("error",detail);
                        }
                    }
                }
                checks.add(passed);
                if(i<count)samples.add(actual);
            }
        }
        return response;
    }
    public static void main(String[] args)throws Exception {
        var job=obj(Json.parse(new String(System.in.readAllBytes(),StandardCharsets.UTF_8)));
        System.out.print(Json.stringify(evaluate(job)));
    }
}
