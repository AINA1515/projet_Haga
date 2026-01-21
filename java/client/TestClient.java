package client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class TestClient {
    public static void main(String[] args) throws Exception {
        String host = "localhost";
        int port = 5000;
        int id = 0;
        String name = "TestUser";

        // java -cp "class:lib/flatlaf-3.7.jar" client.TestClient 3 "Rakoto";

        if (args.length >= 1) {
            try { id = Integer.parseInt(args[0]); } catch (Exception ex) { id = 0; }
        }
        if (args.length >= 2) name = args[1];
        if (args.length >= 3) host = args[2];
        if (args.length >= 4) port = Integer.parseInt(args[3]);

        System.out.println("Connecting to " + host + ":" + port + " as '" + name + "' (id=" + id + ")...");
        try (Socket s = new Socket(host, port)) {
            PrintWriter out = new PrintWriter(s.getOutputStream(), true);
            BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream()));

            // send initial identification line
            if (id > 0) {
                out.println("ID:" + id + ":" + name);
            } else {
                out.println(name);
            }

            // thread to read server responses (if any)
            Thread reader = new Thread(() -> {
                try {
                    String ln;
                    while ((ln = in.readLine()) != null) {
                        System.out.println("<SERVER> " + ln);
                    }
                } catch (Exception e) {
                    // ignore
                }
            });
            reader.setDaemon(true);
            reader.start();

            // read from stdin and send lines
            BufferedReader stdin = new BufferedReader(new InputStreamReader(System.in));
            System.out.println("Type messages to send. 'exit' to quit.");
            String line;
            while ((line = stdin.readLine()) != null) {
                if (line.trim().equalsIgnoreCase("exit")) break;
                out.println(line);
            }
        }

        System.out.println("Client closed.");
    }
}
