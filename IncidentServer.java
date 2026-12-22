import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

public class IncidentServer {
    record Incident(long id, String title, String severity, String status, String createdAt) {
        String json() {
            return "{\"id\":"+id+",\"title\":"+quote(title)+",\"severity\":"+quote(severity)
                +",\"status\":"+quote(status)+",\"createdAt\":"+quote(createdAt)+"}";
        }
    }
    private final ConcurrentSkipListMap<Long, Incident> incidents = new ConcurrentSkipListMap<>();
    private final java.util.concurrent.atomic.AtomicLong sequence = new java.util.concurrent.atomic.AtomicLong();
    static String quote(String s) {
        StringBuilder out = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch(c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                default -> { if (c < 32) out.append(String.format("\\u%04x",(int)c)); else out.append(c); }
            }
        }
        return out.append('"').toString();
    }
    static void reply(HttpExchange x, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        x.getResponseHeaders().set("Cache-Control","no-store");
        x.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = x.getResponseBody()) { out.write(bytes); }
    }
    static Map<String,String> form(HttpExchange x) throws IOException {
        byte[] body = x.getRequestBody().readNBytes(8193);
        if (body.length > 8192) throw new IllegalArgumentException("Request too large");
        Map<String,String> values = new HashMap<>();
        for (String pair : new String(body, StandardCharsets.UTF_8).split("&")) {
            String[] parts = pair.split("=",2);
            if(parts.length==2) values.put(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                    URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
        }
        return values;
    }
    void route(HttpExchange x) throws IOException {
        String method=x.getRequestMethod(), path=x.getRequestURI().getPath();
        try {
            if (path.equals("/health") && method.equals("GET")) { reply(x,200,"{\"status\":\"ok\"}"); return; }
            if (path.equals("/incidents")) {
                if (method.equals("GET")) {
                    reply(x,200,"["+String.join(",",incidents.values().stream().map(Incident::json).toList())+"]"); return;
                }
                if (method.equals("POST")) {
                    Map<String,String> f=form(x);
                    String title=f.getOrDefault("title","").strip();
                    String severity=f.getOrDefault("severity","MEDIUM").toUpperCase(Locale.ROOT);
                    if(title.isBlank() || title.length()>200 || !Set.of("LOW","MEDIUM","HIGH","CRITICAL").contains(severity))
                        throw new IllegalArgumentException("Provide a title (1-200 characters) and valid severity");
                    long id=sequence.incrementAndGet();
                    Incident item=new Incident(id,title,severity,"OPEN",Instant.now().toString());
                    incidents.put(id,item);
                    x.getResponseHeaders().set("Location","/incidents/"+id);
                    reply(x,201,item.json()); return;
                }
                reply(x,405,"{\"error\":\"method not allowed\"}"); return;
            }
            if (path.matches("/incidents/[0-9]+")) {
                long id=Long.parseLong(path.substring("/incidents/".length()));
                Incident found=incidents.get(id);
                if(found==null){reply(x,404,"{\"error\":\"incident not found\"}");return;}
                if(method.equals("GET")){reply(x,200,found.json());return;}
                if(method.equals("PATCH")){
                    String status=form(x).getOrDefault("status","").toUpperCase(Locale.ROOT);
                    if(!Set.of("OPEN","INVESTIGATING","RESOLVED").contains(status))
                        throw new IllegalArgumentException("Invalid status");
                    Incident updated=incidents.computeIfPresent(id,(key,old)->new Incident(old.id(),old.title(),old.severity(),status,old.createdAt()));
                    reply(x,200,updated.json()); return;
                }
                reply(x,405,"{\"error\":\"method not allowed\"}");return;
            }
            reply(x,404,"{\"error\":\"not found\"}");
        } catch(IllegalArgumentException err) { reply(x,400,"{\"error\":"+quote(err.getMessage())+"}"); }
        finally { x.close(); }
    }
    public static void main(String[] args) throws IOException {
        String host=args.length>0?args[0]:"127.0.0.1";
        int port=args.length>1?Integer.parseInt(args[1]):8080;
        HttpServer server=HttpServer.create(new InetSocketAddress(host,port),0);
        IncidentServer app=new IncidentServer();
        server.createContext("/",app::route);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Incident API: http://"+host+":"+server.getAddress().getPort());
    }
}
