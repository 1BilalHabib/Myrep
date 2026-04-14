import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class RearrangeWebApp {
    public static void main(String[] args) throws IOException {
        int port = 8080;
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", RearrangeWebApp::handleIndex);
        server.createContext("/rearrange", RearrangeWebApp::handleRearrange);
        server.setExecutor(null);
        server.start();

        System.out.println("Server running on http://localhost:" + port);
    }

    private static void handleIndex(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed", "text/plain; charset=UTF-8");
            return;
        }

        String html = """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8" />
                    <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                    <title>Rearrange Order</title>
                    <style>
                        body { font-family: Arial, sans-serif; margin: 40px; max-width: 760px; }
                        h1 { margin-bottom: 0.2rem; }
                        p { color: #444; }
                        form { margin-top: 1.2rem; }
                        label { display: block; margin: 12px 0 6px; font-weight: 600; }
                        input, button { font-size: 16px; padding: 10px; width: 100%; box-sizing: border-box; }
                        button { margin-top: 14px; cursor: pointer; }
                        .hint { color: #666; font-size: 14px; margin-top: 6px; }
                    </style>
                </head>
                <body>
                    <h1>Rearrange Array Order</h1>
                    <p>
                        Enter array values and order indices.
                        Rule: <code>result[i] = arr[order[i]]</code>
                    </p>

                    <form method="POST" action="/rearrange">
                        <label for="arr">Array values (comma separated)</label>
                        <input id="arr" name="arr" value="10,20,30,40" required />

                        <label for="order">Order indices (comma separated)</label>
                        <input id="order" name="order" value="2,0,3,1" required />
                        <div class="hint">Indices must be in range [0, n-1].</div>

                        <button type="submit">Rearrange</button>
                    </form>
                </body>
                </html>
                """;

        sendResponse(exchange, 200, html, "text/html; charset=UTF-8");
    }

    private static void handleRearrange(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendResponse(exchange, 405, "Method Not Allowed", "text/plain; charset=UTF-8");
            return;
        }

        String responseHtml;
        int status;
        try {
            String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            Map<String, String> form = parseFormBody(requestBody);
            String arrValue = form.getOrDefault("arr", "");
            String orderValue = form.getOrDefault("order", "");
            List<Integer> arr = parseCsvIntegers(arrValue);
            List<Integer> order = parseCsvIntegers(orderValue);
            List<Integer> rearranged = rearrange(arr, order);

            responseHtml = """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head>
                        <meta charset="UTF-8" />
                        <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                        <title>Result</title>
                        <style>
                            body { font-family: Arial, sans-serif; margin: 40px; max-width: 760px; }
                            .box { background: #f4f7fb; border: 1px solid #dbe5f0; border-radius: 8px; padding: 14px; }
                            a { display: inline-block; margin-top: 14px; }
                        </style>
                    </head>
                    <body>
                        <h1>Rearranged Result</h1>
                        <div class="box">
                            <p><strong>Input array:</strong> %s</p>
                            <p><strong>Order:</strong> %s</p>
                            <p><strong>Result:</strong> %s</p>
                        </div>
                        <a href="/">Try another input</a>
                    </body>
                    </html>
                    """.formatted(arr, order, rearranged);
            status = 200;
        } catch (IllegalArgumentException ex) {
            responseHtml = """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head><meta charset="UTF-8" /><title>Error</title></head>
                    <body>
                        <h1>Input Error</h1>
                        <p>%s</p>
                        <a href="/">Go back</a>
                    </body>
                    </html>
                    """.formatted(escapeHtml(ex.getMessage()));
            status = 400;
        } catch (Exception ex) {
            responseHtml = """
                    <!DOCTYPE html>
                    <html lang="en">
                    <head><meta charset="UTF-8" /><title>Error</title></head>
                    <body>
                        <h1>Server Error</h1>
                        <p>Something went wrong while processing your request.</p>
                        <a href="/">Go back</a>
                    </body>
                    </html>
                    """;
            status = 500;
        }

        sendResponse(exchange, status, responseHtml, "text/html; charset=UTF-8");
    }

    private static List<Integer> rearrange(List<Integer> arr, List<Integer> order) {
        if (arr.size() != order.size()) {
            throw new IllegalArgumentException("Array and order must have the same length.");
        }

        List<Integer> result = new ArrayList<>(arr.size());
        for (int i = 0; i < arr.size(); i++) {
            result.add(0);
        }

        boolean[] seen = new boolean[arr.size()];
        for (int i = 0; i < order.size(); i++) {
            int idx = order.get(i);
            if (idx < 0 || idx >= arr.size()) {
                throw new IllegalArgumentException("Order index out of range at position " + i + ": " + idx);
            }
            if (seen[idx]) {
                throw new IllegalArgumentException("Order must not contain duplicate indices. Duplicate: " + idx);
            }
            seen[idx] = true;
            result.set(i, arr.get(idx));
        }

        return result;
    }

    private static List<Integer> parseCsvIntegers(String csv) {
        if (csv == null || csv.trim().isEmpty()) {
            throw new IllegalArgumentException("Input cannot be empty.");
        }

        String normalized = csv.trim();
        if (normalized.startsWith("[") && normalized.endsWith("]")) {
            normalized = normalized.substring(1, normalized.length() - 1).trim();
        }
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("Input cannot be empty.");
        }

        String[] parts = normalized.split("[,\\s]+");
        List<Integer> values = new ArrayList<>();
        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("Invalid CSV format: empty value.");
            }
            try {
                values.add(Integer.parseInt(trimmed));
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("Invalid integer: " + trimmed);
            }
        }
        return values;
    }

    private static Map<String, String> parseFormBody(String body) {
        Map<String, String> formValues = new HashMap<>();
        String[] pairs = body.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf('=');
            if (idx < 0) {
                continue;
            }
            String k = decodeUrlComponent(pair.substring(0, idx));
            String v = decodeUrlComponent(pair.substring(idx + 1));
            formValues.put(k, v);
        }
        return formValues;
    }

    private static String decodeUrlComponent(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private static String escapeHtml(String input) {
        return input
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    private static void sendResponse(HttpExchange exchange, int statusCode, String body, String contentType) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }
}
