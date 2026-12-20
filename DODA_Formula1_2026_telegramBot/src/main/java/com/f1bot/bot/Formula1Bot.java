package com.f1bot.bot;

import com.f1bot.api.F1Client;
import com.f1bot.api.F1Service;
import com.f1bot.config.ConfigManager;
import com.f1bot.database.DatabaseManager;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;

import java.util.List;
import java.util.Locale;

public class Formula1Bot extends TelegramLongPollingBot {
    private final ConfigManager config;
    private final F1Service service;

    public Formula1Bot() throws Exception {
        config = ConfigManager.getInstance();
        DatabaseManager db = new DatabaseManager(config.getDbPath());
        service = new F1Service(new F1Client(db));
    }

    @Override
    public String getBotUsername() {
        return config.getBotUsername();
    }

    @Override
    public String getBotToken() {
        return config.getBotToken();
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (update.hasCallbackQuery()) {
            var callback = update.getCallbackQuery();
            AnswerCallbackQuery answer = new AnswerCallbackQuery();
            answer.setCallbackQueryId(callback.getId());
            try {
                execute(answer);
            } catch (TelegramApiException e) {
                System.err.println("Errore risposta pulsante.");
            }
            if (callback.getMessage() != null) {
                gestisciComando(callback.getMessage().getChatId(), callback.getData());
            }
        } else if (update.hasMessage() && update.getMessage().hasText()) {
            gestisciComando(update.getMessage().getChatId(), update.getMessage().getText());
        }
    }

    private void gestisciComando(long chatId, String testo) {
        if (testo == null || testo.isBlank()) return;
        String[] parti = testo.trim().split("\\s+", 2);
        String comando = parti[0].toLowerCase(Locale.ROOT).split("@", 2)[0];
        String argomento = parti.length > 1 ? parti[1].trim() : "";
        try {
            switch (comando) {
                case "/start", "/menu" -> mostraMenu(chatId);
                case "/gare", "/calendario" -> invia(chatId, service.calendario());
                case "/gara" -> invia(chatId, argomento.isBlank()
                        ? "Uso: /gara 1 oppure /gara Monza" : service.dettaglioGara(argomento));
                case "/prossima" -> invia(chatId, service.prossima());
                case "/risultati", "/ultima" -> invia(chatId, service.risultati(argomento, false));
                case "/podio" -> invia(chatId, service.risultati(argomento, true));
                case "/piloti" -> invia(chatId, service.classificaPiloti(argomento));
                case "/costruttori" -> invia(chatId, service.classificaCostruttori());
                case "/help" -> invia(chatId, """
                        🏎️ COMANDI FORMULA 1 2026

                        /menu - Menu principale
                        /gare - Calendario completo
                        /gara 1 - Dettagli del GP numero 1
                        /gara Monza - Cerca un GP
                        /prossima - Prossimo GP
                        /risultati - Risultati dell'ultima gara
                        /risultati 1 - Risultati del GP numero 1
                        /risultati Monza - Cerca risultati per circuito
                        /podio 1 - Primi tre classificati
                        /piloti - Classifica piloti con punti
                        /piloti Leclerc - Cerca un pilota in classifica
                        /costruttori - Classifica scuderie con punti
                        """);
                default -> invia(chatId, "Comando non riconosciuto. Usa /menu o /help.");
            }
        } catch (Exception e) {
            invia(chatId, "Dati F1 momentaneamente non disponibili. Riprova tra poco.");
            System.err.println("Errore nella richiesta F1: " + e.getClass().getSimpleName());
        }
    }

    private void mostraMenu(long chatId) {
        InlineKeyboardMarkup tastiera = new InlineKeyboardMarkup();
        tastiera.setKeyboard(List.of(
                List.of(pulsante("📅 Calendario", "/gare"), pulsante("⏭ Prossimo GP", "/prossima")),
                List.of(pulsante("🏁 Ultimi risultati", "/risultati"), pulsante("🥇 Ultimo podio", "/podio")),
                List.of(pulsante("🏆 Piloti", "/piloti"), pulsante("🏆 Costruttori", "/costruttori")),
                List.of(pulsante("❔ Aiuto", "/help"))
        ));
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText("🏎️ FORMULA 1 2026\n\nBenvenuto! Consulta gare, risultati e classifiche del mondiale.");
        message.setReplyMarkup(tastiera);
        inviaMessaggio(message);
    }

    private InlineKeyboardButton pulsante(String testo, String comando) {
        InlineKeyboardButton button = new InlineKeyboardButton();
        button.setText(testo);
        button.setCallbackData(comando);
        return button;
    }

    private void invia(long chatId, String testo) {
        // Telegram accetta al massimo 4096 caratteri per messaggio.
        SendMessage message = new SendMessage();
        message.setChatId(String.valueOf(chatId));
        message.setText(testo);
        inviaMessaggio(message);
    }

    private void inviaMessaggio(SendMessage message) {
        try {
            execute(message);
        } catch (TelegramApiException e) {
            System.err.println("Errore invio messaggio.");
        }
    }
}
