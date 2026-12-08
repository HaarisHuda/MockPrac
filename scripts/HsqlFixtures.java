import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Trusted authoring bridge. Reads one JSON request per line from the content builder. */
class HsqlFixtures {
    public static void main(String[] args) throws Exception {
        HsqlFixture db=null;
        List<Object> schema=null, papers=null;
        Map<String,Object> hidden=null;
        var input=new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for(String line; (line=input.readLine())!=null;) {
            Object reply;
            try {
                var job=PracticeServer.obj(PracticeServer.Json.parse(line));
                if(job.containsKey("paper")){
                    if(papers==null){
                        papers=PracticeServer.arr(PracticeServer.readJson(PracticeServer.ROOT.resolve("web/sql/sets.json")));
                        hidden=PracticeServer.obj(PracticeServer.readJson(PracticeServer.ROOT.resolve("sql-data/hidden.json")));
                    }
                    reply=SqlJudge.evaluate(SqlJudge.job(job,papers,hidden));
                } else if(job.containsKey("ddl")) {
                    var ddl=PracticeServer.arr(job.get("ddl"));
                    if(!ddl.equals(schema)){
                        if(db!=null)db.close();
                        db=new HsqlFixture(ddl,PracticeServer.arr(job.get("tables")));
                        schema=ddl;
                    }
                    db.load(PracticeServer.arr(job.get("rows")));
                    reply=true;
                } else {
                    var table=db.select(job.get("sql").toString(),1000);
                    if(table.truncated())throw new IllegalStateException("Fixture result exceeds 1000 rows");
                    reply=Map.of("columns",table.columns(),"rows",table.rows());
                }
            } catch(Exception e){reply=Map.of("error",e.toString());}
            System.out.println(PracticeServer.Json.stringify(reply));
        }
        if(db!=null)db.close();
    }
}
