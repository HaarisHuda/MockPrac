import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;

/** One rootless Podman container per hosted submission. The local judge also runs inside it. */
final class HostedJudge extends PracticeServer {
    static Map<String,Object> run(Map<String,Object> problem,Map<String,Object> files,String mode)throws Exception{
        var raw=isolated(map("problem",problem.get("id"),"files",files,"mode",mode));
        // Only accept known statuses and reconstruct all test names and expectations from the web server's copy.
        Map<String,Object> result=map("id",UUID.randomUUID().toString(),"time",java.time.Instant.now().toString(),
            "durationMs",raw.get("durationMs") instanceof Number n?n.longValue():0,"mode",mode);
        String status=str(raw.get("status"));
        if(Set.of("compile_error","compile_timeout").contains(status)){
            result.put("status",status);String diagnostics=str(raw.get("diagnostics"));
            result.put("diagnostics",diagnostics.substring(0,Math.min(diagnostics.length(),12000)));return result;
        }
        Map<String,String> statuses=new HashMap<>();
        for(Object item:arr(raw.get("results"))){
            var r=obj(item);String value=str(r.get("status"));
            if(Set.of("passed","failed","blocked","runtime_error","time_limit","output_limit").contains(value))statuses.put(str(r.get("id")),value);
        }
        List<Map<String,Object>> rows=new ArrayList<>();
        for(Object item:arr(problem.get("tests"))){
            var row=new LinkedHashMap<>(obj(item));if(mode.equals("samples")&&!Boolean.TRUE.equals(row.get("sample")))continue;
            row.put("status",statuses.getOrDefault(str(row.get("id")),"runtime_error"));rows.add(row);
        }
        result.put("results",rows);result.put("status",!rows.isEmpty()&&rows.stream().allMatch(r->"passed".equals(r.get("status")))?"passed":"failed");
        for(String category:List.of("structural","functional")){
            var group=rows.stream().filter(r->category.equals(r.get("category"))).toList();
            result.put(category,map("total",group.size(),"passed",group.stream().filter(r->"passed".equals(r.get("status"))).count()));
        }
        return result;
    }

    static Map<String,Object> isolated(Map<String,Object> job)throws Exception{
        String name="practice-"+UUID.randomUUID();
        Path dir=Files.createTempDirectory("practice-job-"),input=dir.resolve("input"),report=dir.resolve("report");
        try{
            Files.writeString(input,Json.stringify(job));
            var command=List.of("podman","run","--rm","--pull=never","--name",name,"--interactive","--network=none",
                "--read-only","--read-only-tmpfs=false","--user=65532:65532","--cap-drop=ALL","--security-opt=no-new-privileges",
                "--memory=512m","--memory-swap=512m","--cpus=1","--pids-limit=96","--ulimit=fsize=8388608:8388608",
                "--http-proxy=false","--log-driver=none","--timeout=60",
                "--tmpfs=/tmp:rw,nosuid,nodev,size=32m,mode=1777","--tmpfs=/lab/tmp:rw,nosuid,nodev,size=48m,mode=1777",
                "localhost/mockprac-judge:1");
            int exit=process(new ProcessBuilder(command).redirectInput(input.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD),report,70);
            require(exit==0 && Files.size(report)<1000000,503,"The isolated runner is unavailable. Try again.");
            return obj(Json.parse(Files.readString(report)));
        }finally{
            try{
                Process cleanup=new ProcessBuilder("podman","rm","--force","--ignore",name).redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                if(!cleanup.waitFor(5,TimeUnit.SECONDS))cleanup.destroyForcibly();
            }finally{Files.deleteIfExists(input);Files.deleteIfExists(report);Files.deleteIfExists(dir);}
        }
    }

    public static void main(String[] args)throws Exception{
        var submission=obj(Json.parse(new String(System.in.readNBytes(600001),StandardCharsets.UTF_8)));
        if("hsql".equals(submission.get("engine"))){System.out.print(Json.stringify(SqlJudge.evaluate(submission)));return;}
        loadProblems();var p=problem(str(submission.get("problem")));String mode=str(submission.get("mode"));
        require(Set.of("all","samples").contains(mode),400,"Invalid mode.");
        System.out.print(Json.stringify(judge(p,validateFiles(p,submission.get("files")),mode)));
    }
}
