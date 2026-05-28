import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.awt.Desktop;
import java.io.*;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

// Main Class for the application
public class EventManagementSystem {

    public static void main(String[] args) {
        try {
            // Create a server listening on a dynamic available port (0)
            HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
            int port = server.getAddress().getPort();
            
            // Initialize main OOP components
            EventManager manager = new EventManager();
            
            // Map paths to their respective Handlers
            server.createContext("/", new StaticFileHandler());
            server.createContext("/api/events", new ApiHandler(manager));
            
            server.setExecutor(null); // default executor
            server.start();
            System.out.println("Starting Event Management System server...");
            System.out.println("Server is running on port " + port);
            
            // Automatically open the website using the default web browser (Desktop API)
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                System.out.println("Opening website in the default browser...");
                Desktop.getDesktop().browse(new URI("http://localhost:" + port));
            } else {
                System.out.println("Please open your browser and navigate to http://localhost:" + port);
            }
            
        } catch (Exception e) {
            System.err.println("Failed to start server. Try closing any application already listening to port 8080.");
            e.printStackTrace();
        }
    }
}

// --- OOP Data Model ---

// Represents an Event entity with encapsulated fields and behaviors
class Event {
    private String id;
    private String name;
    private String date;
    private String location;
    private String duration;
    private String price;

    public Event(String id, String name, String date, String location, String duration, String price) {
        this.id = id;
        this.name = name;
        this.date = date;
        this.location = location;
        this.duration = duration;
        this.price = price;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDate() { return date; }
    public String getLocation() { return location; }
    public String getDuration() { return duration; }
    public String getPrice() { return price; }
    
    // Converts this object to a simple JSON string representation
    public String toJson() {
        return String.format("{\"id\":\"%s\", \"name\":\"%s\", \"date\":\"%s\", \"location\":\"%s\", \"duration\":\"%s\", \"price\":\"%s\"}",
            sanitize(id), sanitize(name), sanitize(date), sanitize(location), sanitize(duration), sanitize(price));
    }
    
    // Simple helper to prevent JSON splitting errors
    private String sanitize(String input) {
        if(input == null) return "";
        return input.replace("\"", "\\\"");
    }
}

// Controller holding state (Encapsulates logic for storing events)
class EventManager {
    private List<Event> events;

    public EventManager() {
        this.events = new ArrayList<>();
        
        // Add sample data so the page isn't totally empty!
        events.add(new Event("1", "Advanced Java OOP Workshop", "2026-05-15T18:00", "Virtual Hall B", "2 Days", "$49"));
    }

    public void addEvent(Event e) {
        events.add(e);
    }

    public List<Event> getEvents() {
        return events;
    }

    public void deleteEvent(String id) {
        events.removeIf(e -> e.getId().equals(id));
    }
}


// --- Network and HTTP Handlers ---

// Handler for serving the frontend HTML
class StaticFileHandler implements HttpHandler {
    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        
        // Ensure visiting root routes to index.html
        if (path.equals("/")) {
            path = "index.html"; 
        } else {
            path = path.substring(1); 
        }
        
        File file = new File(path);
        
        if (file.exists() && !file.isDirectory()) {
            byte[] bytes = Files.readAllBytes(Paths.get(file.getAbsolutePath()));
            String contentType = "text/plain";
            if (path.endsWith(".html")) contentType = "text/html; charset=UTF-8";
            else if (path.endsWith(".css")) contentType = "text/css";
            else if (path.endsWith(".js")) contentType = "application/javascript";
            
            exchange.getResponseHeaders().set("Content-Type", contentType);
            exchange.sendResponseHeaders(200, bytes.length);
            OutputStream os = exchange.getResponseBody();
            os.write(bytes);
            os.close();
        } else {
            String response = "404 (Not Found)\n";
            exchange.sendResponseHeaders(404, response.length());
            OutputStream os = exchange.getResponseBody();
            os.write(response.getBytes());
            os.close();
        }
    }
}

// API Handler to handle interactions between frontend and the EventManager backend
class ApiHandler implements HttpHandler {
    private EventManager manager;
    
    public ApiHandler(EventManager manager) {
        this.manager = manager;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        
        if ("GET".equalsIgnoreCase(method)) {
            // Converts internal objects to JSON Array
            List<Event> events = manager.getEvents();
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < events.size(); i++) {
                json.append(events.get(i).toJson());
                if (i < events.size() - 1) {
                    json.append(",");
                }
            }
            json.append("]");
            
            byte[] response = json.toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, response.length);
            OutputStream os = exchange.getResponseBody();
            os.write(response);
            os.close();
            
        } else if ("POST".equalsIgnoreCase(method)) {
            // Parses incoming Form data elements sent from fetch() call
            InputStreamReader isr = new InputStreamReader(exchange.getRequestBody(), StandardCharsets.UTF_8);
            BufferedReader br = new BufferedReader(isr);
            StringBuilder buf = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) {
                buf.append(line);
            }
            
            String[] pairs = buf.toString().split("&");
            String name = "", date = "", location = "", duration = "", price = "";
            for (String pair : pairs) {
                String[] kv = pair.split("=");
                if (kv.length == 2) {
                    String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8.name());
                    String value = URLDecoder.decode(kv[1], StandardCharsets.UTF_8.name());
                    if ("name".equals(key)) name = value;
                    else if ("date".equals(key)) date = value;
                    else if ("location".equals(key)) location = value;
                    else if ("duration".equals(key)) duration = value;
                    else if ("price".equals(key)) price = value;
                }
            }
            
            // Business Logic Check & Store Action
            if (!name.isEmpty() && !date.isEmpty() && !location.isEmpty()) {
                Event newEvent = new Event(String.valueOf(System.currentTimeMillis()), name, date, location, duration, price);
                manager.addEvent(newEvent); // utilizing EventManager controller layer
                
                String res = "{\"status\":\"success\"}";
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(200, res.length());
                OutputStream os = exchange.getResponseBody();
                os.write(res.getBytes());
                os.close();
            } else {
                String res = "{\"status\":\"error\", \"message\":\"Missing fields\"}";
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(400, res.length());
                OutputStream os = exchange.getResponseBody();
                os.write(res.getBytes());
                os.close();
            }
        } else if ("DELETE".equalsIgnoreCase(method)) {
            String query = exchange.getRequestURI().getQuery();
            if (query != null && query.startsWith("id=")) {
                String id = query.substring(3);
                manager.deleteEvent(id);
                String res = "{\"status\":\"success\"}";
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(200, res.length());
                OutputStream os = exchange.getResponseBody();
                os.write(res.getBytes());
                os.close();
            } else {
                String res = "{\"status\":\"error\", \"message\":\"Missing id\"}";
                exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
                exchange.sendResponseHeaders(400, res.length());
                OutputStream os = exchange.getResponseBody();
                os.write(res.getBytes());
                os.close();
            }
        }
    }
}
