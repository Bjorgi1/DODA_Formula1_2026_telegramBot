package com;

import com.f1bot.bot.Formula1Bot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;

public class Main {
    public static void main(String[] args) {
        try {
            Formula1Bot bot = new Formula1Bot();
            TelegramBotsApi botsApi = new TelegramBotsApi(DefaultBotSession.class);
            botsApi.registerBot(bot);
            System.out.println("Bot Formula 1 2026 avviato!");
            System.out.println("Username: " + bot.getBotUsername());
            System.out.println("In attesa di messaggi...");
        } catch (Exception e) {
            System.err.println("Errore di avvio: verifica config.properties, SQLite e la connessione.");
        }
    }
}
