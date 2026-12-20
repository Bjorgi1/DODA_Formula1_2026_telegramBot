package com.f1bot.api;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class F1Service {
    private final F1Client api;

    public F1Service(F1Client api) {
        this.api = api;
    }

    public record Calendario(JsonArray gare, String fonte) {}

    public Calendario getCalendario() throws IOException {
        F1Client.Dati dati = api.get("races/");
        return new Calendario(dati.mrData().getAsJsonObject("RaceTable")
                .getAsJsonArray("Races"), dati.fonte());
    }

    public String calendario() throws IOException {
        Calendario calendario = getCalendario();
        if (calendario.gare().isEmpty()) return "Calendario 2026 non disponibile." + calendario.fonte();
        StringBuilder testo = new StringBuilder("🏁 CALENDARIO F1 2026\n\n");
        for (JsonElement elemento : calendario.gare()) {
            JsonObject gara = elemento.getAsJsonObject();
            testo.append(valore(gara, "round")).append(". ")
                    .append(valore(gara, "raceName")).append(" — ")
                    .append(valore(gara, "date")).append("\n");
        }
        return testo + "\nUsa /gara 1 o /risultati 1 per scegliere un GP." + calendario.fonte();
    }

    private List<JsonObject> cercaGare(JsonArray gare, String ricerca) {
        List<JsonObject> trovate = new ArrayList<>();
        String query = normalizza(ricerca);
        for (JsonElement elemento : gare) {
            JsonObject gara = elemento.getAsJsonObject();
            JsonObject circuito = gara.getAsJsonObject("Circuit");
            JsonObject luogo = circuito.getAsJsonObject("Location");
            String dati = normalizza(valore(gara, "raceName") + " "
                    + valore(circuito, "circuitName") + " "
                    + valore(circuito, "circuitId") + " "
                    + valore(luogo, "locality") + " " + valore(luogo, "country"));
            boolean match = query.matches("[0-9]+")
                    ? query.equals(valore(gara, "round"))
                    : dati.contains(query);
            if (match) trovate.add(gara);
        }
        return trovate;
    }

    public String dettaglioGara(String ricerca) throws IOException {
        Calendario calendario = getCalendario();
        List<JsonObject> trovate = cercaGare(calendario.gare(), ricerca);
        if (trovate.size() != 1) return messaggioRicerca(trovate) + calendario.fonte();
        return scheda(trovate.getFirst()) + calendario.fonte();
    }

    public String prossima() throws IOException {
        Calendario calendario = getCalendario();
        LocalDate oggi = LocalDate.now(ZoneId.of("Europe/Rome"));
        for (JsonElement elemento : calendario.gare()) {
            JsonObject gara = elemento.getAsJsonObject();
            String data = valore(gara, "date");
            if (data.matches("\\d{4}-\\d{2}-\\d{2}") && !LocalDate.parse(data).isBefore(oggi)) {
                return "📅 PROSSIMO GP (o GP di oggi)\n\n" + scheda(gara) + calendario.fonte();
            }
        }
        return "Non ci sono altri GP nel calendario 2026." + calendario.fonte();
    }

    private String scheda(JsonObject gara) {
        JsonObject circuito = gara.getAsJsonObject("Circuit");
        JsonObject luogo = circuito.getAsJsonObject("Location");
        return "🏎️ " + valore(gara, "raceName") + "\n"
                + "Round: " + valore(gara, "round") + "\n"
                + "Data: " + valore(gara, "date") + "\n"
                + "Orario (UTC): " + valore(gara, "time").replace("Z", "") + "\n"
                + "Circuito: " + valore(circuito, "circuitName") + "\n"
                + "Luogo: " + valore(luogo, "locality") + ", " + valore(luogo, "country");
    }

    private String messaggioRicerca(List<JsonObject> trovate) {
        if (trovate.isEmpty()) return "GP non trovato. Usa /gare e controlla il nome o il numero.";
        StringBuilder testo = new StringBuilder("Più GP corrispondono alla ricerca. Scegli il numero:\n");
        for (JsonObject gara : trovate) {
            testo.append(valore(gara,"round")).append(". ").append(valore(gara,"raceName")).append("\n");
        }
        return testo.toString();
    }

    public String risultati(String ricerca, boolean soloPodio) throws IOException {
        String round = "last";
        if (!ricerca.isBlank() && !ricerca.equalsIgnoreCase("ultima")) {
            if (ricerca.matches("[1-9][0-9]?")) round = ricerca;
            else {
                Calendario calendario = getCalendario();
                List<JsonObject> trovate = cercaGare(calendario.gare(), ricerca);
                if (trovate.size() != 1) return messaggioRicerca(trovate) + calendario.fonte();
                round = valore(trovate.getFirst(), "round");
            }
        }
        F1Client.Dati dati = api.get(round + "/results/");
        JsonArray gare = dati.mrData().getAsJsonObject("RaceTable").getAsJsonArray("Races");
        if (gare.isEmpty()) return "Risultati non ancora disponibili per questo GP." + dati.fonte();
        JsonObject gara = gare.get(0).getAsJsonObject();
        JsonArray risultati = gara.getAsJsonArray("Results");
        if (risultati == null || risultati.isEmpty())
            return "Risultati non ancora disponibili per questo GP." + dati.fonte();
        StringBuilder testo = new StringBuilder(soloPodio ? "🏆 PODIO\n" : "🏁 RISULTATI GARA\n");
        testo.append(valore(gara, "raceName")).append(" — ").append(valore(gara, "date")).append("\n\n");
        int limite = soloPodio ? Math.min(3, risultati.size()) : risultati.size();
        for (int i = 0; i < limite; i++) {
            JsonObject riga = risultati.get(i).getAsJsonObject();
            String posizione = valore(riga, "positionText");
            if (posizione.equals("N/D")) posizione = valore(riga, "position");
            testo.append(posizione).append(". ").append(nomePilota(riga.getAsJsonObject("Driver")))
                    .append(" | ").append(valore(riga.getAsJsonObject("Constructor"), "name"))
                    .append(" | ").append(valore(riga, "points")).append(" pt\n");
        }
        return testo + dati.fonte();
    }

    public String classificaPiloti(String ricerca) throws IOException {
        F1Client.Dati dati = api.get("driverstandings/");
        JsonArray liste = dati.mrData().getAsJsonObject("StandingsTable").getAsJsonArray("StandingsLists");
        if (liste.isEmpty()) return "Classifica piloti 2026 non disponibile." + dati.fonte();
        JsonObject lista = liste.get(0).getAsJsonObject();
        JsonArray classifica = lista.getAsJsonArray("DriverStandings");
        StringBuilder testo = new StringBuilder("🏆 CLASSIFICA PILOTI 2026\nDopo il round ")
                .append(valore(lista, "round")).append("\n\n");
        int trovati = 0;
        for (JsonElement elemento : classifica) {
            JsonObject riga = elemento.getAsJsonObject();
            JsonObject pilota = riga.getAsJsonObject("Driver");
            String nome = nomePilota(pilota);
            if (!ricerca.isBlank() && !normalizza(nome + " " + valore(pilota, "code"))
                    .contains(normalizza(ricerca))) continue;
            JsonArray team = riga.getAsJsonArray("Constructors");
            List<String> nomi = new ArrayList<>();
            for (JsonElement t : team) nomi.add(valore(t.getAsJsonObject(), "name"));
            testo.append(valore(riga, "position")).append(". ").append(nome)
                    .append(" — ").append(valore(riga, "points")).append(" pt")
                    .append(" | ").append(String.join(", ", nomi)).append("\n");
            trovati++;
        }
        if (trovati == 0) return "Nessun pilota trovato nella classifica 2026." + dati.fonte();
        return testo + dati.fonte();
    }

    public String classificaCostruttori() throws IOException {
        F1Client.Dati dati = api.get("constructorstandings/");
        JsonArray liste = dati.mrData().getAsJsonObject("StandingsTable").getAsJsonArray("StandingsLists");
        if (liste.isEmpty()) return "Classifica costruttori 2026 non disponibile." + dati.fonte();
        JsonObject lista = liste.get(0).getAsJsonObject();
        JsonArray classifica = lista.getAsJsonArray("ConstructorStandings");
        if (classifica.isEmpty()) return "Classifica costruttori 2026 non disponibile." + dati.fonte();
        StringBuilder testo = new StringBuilder("🏆 CLASSIFICA COSTRUTTORI 2026\nDopo il round ")
                .append(valore(lista, "round")).append("\n\n");
        for (JsonElement elemento : classifica) {
            JsonObject riga = elemento.getAsJsonObject();
            testo.append(valore(riga, "position")).append(". ")
                    .append(valore(riga.getAsJsonObject("Constructor"), "name"))
                    .append(" — ").append(valore(riga, "points")).append(" pt\n");
        }
        return testo + dati.fonte();
    }

    private String nomePilota(JsonObject pilota) {
        return valore(pilota, "givenName") + " " + valore(pilota, "familyName");
    }

    private String valore(JsonObject oggetto, String campo) {
        JsonElement valore = oggetto.get(campo);
        return valore == null || valore.isJsonNull() ? "N/D" : valore.getAsString();
    }

    private String normalizza(String testo) {
        return Normalizer.normalize(testo.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
    }
}
