package com.f1bot.api;

import com.f1bot.database.DatabaseManager;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.TimeUnit;

public class F1Client {
    private static final String BASE_URL = "https://api.jolpi.ca/ergast/f1/2026/";
    private static final long CACHE_MS = 15 * 60 * 1000;
    private final DatabaseManager db;
    private final OkHttpClient client = new OkHttpClient.Builder()
            .callTimeout(12, TimeUnit.SECONDS).build();

    public F1Client(DatabaseManager db) {
        this.db = db;
    }

    public record Dati(JsonObject mrData, long timestamp, boolean offline) {
        public String fonte() {
            String data = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
                    .withZone(ZoneId.of("Europe/Rome")).format(Instant.ofEpochMilli(timestamp));
            return "\n\nFonte: Jolpica F1 • acquisiti " + data
                    + (offline ? "\n⚠️ API non disponibile: dati salvati, potrebbero non essere aggiornati." : "");
        }
    }

    // Prima verifica la cache locale, poi invia una chiamata HTTP GET.
    public Dati get(String percorso) throws IOException {
        DatabaseManager.DatoSalvato cache = null;
        try {
            cache = db.leggi(percorso);
        } catch (Exception e) {
            System.err.println("Cache non leggibile.");
        }
        if (cache != null && System.currentTimeMillis() - cache.timestamp() < CACHE_MS) {
            try {
                return new Dati(parse(cache.json()), cache.timestamp(), false);
            } catch (Exception e) {
                cache = null;
            }
        }

        Request request = new Request.Builder()
                .url(BASE_URL + percorso + "?limit=100")
                .header("User-Agent", "F1-2026-TelegramBot/1.0")
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("HTTP " + response.code());
            }
            String json = response.body().string();
            JsonObject dati = parse(json);
            long timestamp = System.currentTimeMillis();
            try {
                db.salva(percorso, json, timestamp);
            } catch (Exception e) {
                System.err.println("Impossibile salvare la cache.");
            }
            return new Dati(dati, timestamp, false);
        } catch (Exception e) {
            if (cache != null) {
                try {
                    return new Dati(parse(cache.json()), cache.timestamp(), true);
                } catch (Exception ignored) {
                    // Cache non valida: segnala l'errore.
                }
            }
            throw new IOException("API non disponibile", e);
        }
    }

    private JsonObject parse(String json) {
        JsonObject data = JsonParser.parseString(json).getAsJsonObject().getAsJsonObject("MRData");
        if (data == null) throw new IllegalArgumentException("Risposta JSON non valida");
        return data;
    }
}
