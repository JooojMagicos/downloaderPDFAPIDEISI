import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

import javax.net.ssl.*;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.SecureRandom;
import java.security.cert.X509Certificate;
import java.util.List;

public class Main {

    private static HttpClient createUnsafeHttpClient() throws Exception {
        TrustManager[] trustAllCerts = new TrustManager[]{
                new X509TrustManager() {
                    public void checkClientTrusted(X509Certificate[] certs, String authType) {}
                    public void checkServerTrusted(X509Certificate[] certs, String authType) {}
                    public X509Certificate[] getAcceptedIssuers() { return new X509Certificate[0]; }
                }
        };

        SSLContext sslContext = SSLContext.getInstance("TLS");
        sslContext.init(null, trustAllCerts, new SecureRandom());

        return HttpClient.newBuilder()
                .sslContext(sslContext)
                .followRedirects(HttpClient.Redirect.ALWAYS)
                .build();
    }

    private static void downloadFile(HttpClient client, String url, String outputFile, String apiToken) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("x-api-token", apiToken)
                    .header("Accept", "application/pdf")
                    .header("User-Agent", "Mozilla/5.0")
                    .GET()
                    .build();

            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());

            System.out.println("URL: " + url + " | Status code: " + response.statusCode());

            if (response.statusCode() == 200) {
                try (InputStream in = response.body()) {
                    int firstByte = in.read();
                    if (firstByte == -1) {
                        System.out.println("Arquivo vazio, não será salvo: " + outputFile);
                        return;
                    }

                    try (FileOutputStream out = new FileOutputStream(outputFile)) {
                        out.write(firstByte);
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = in.read(buffer)) != -1) {
                            out.write(buffer, 0, bytesRead);
                        }
                    }
                }
                System.out.println("Baixado com sucesso: " + outputFile);
            } else {
                System.out.println("Falha no download (" + response.statusCode() + "): " + url);
            }

        } catch (Exception e) {
            System.out.println("Erro ao baixar: " + url);
            e.printStackTrace();
        }
    }

    public static void main(String[] args) throws Exception {
        HttpClient client = createUnsafeHttpClient();
        String apiToken = "cody2024";

        // Lê o JSON usando Jackson
        ObjectMapper mapper = new ObjectMapper();
        File jsonFile = new File("tfcs.json");
        List<Relatorio> relatorios = mapper.readValue(jsonFile, new TypeReference<List<Relatorio>>(){});

        for (Relatorio r : relatorios) {
            String id = r.getId();
            String url = "https://deisi.ulusofona.pt/tfc/api/downloadRelatorio/" + id;
            String outputFile = "DEISI" + id + ".pdf";

            downloadFile(client, url, outputFile, apiToken);
        }
    }
}
