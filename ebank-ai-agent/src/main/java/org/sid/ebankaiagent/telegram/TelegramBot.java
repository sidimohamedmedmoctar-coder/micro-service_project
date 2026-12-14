package org.sid.ebankaiagent.telegram;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.sid.ebankaiagent.agents.EbankAiAgent;
import org.sid.ebankaiagent.util.TextSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

// Client Telegram du chatbot : chaque message reçu par le bot est transmis à l'agent IA
@Component
public class TelegramBot implements LongPollingSingleThreadUpdateConsumer {
    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);
    private final EbankAiAgent agent;
    private final String token;
    private TelegramBotsLongPollingApplication botsApplication;
    private TelegramClient telegramClient;

    public TelegramBot(EbankAiAgent agent, @Value("${telegram.bot.token:}") String token) {
        this.agent = agent;
        this.token = token;
    }

    @PostConstruct
    public void start() {
        if (token.isBlank()) {
            log.info("Bot Telegram désactivé : la variable d'environnement TELEGRAM_BOT_TOKEN n'est pas définie");
            return;
        }
        try {
            telegramClient = new OkHttpTelegramClient(token);
            botsApplication = new TelegramBotsLongPollingApplication();
            botsApplication.registerBot(token, this);
            log.info("Bot Telegram démarré");
        } catch (TelegramApiException e) {
            log.error("Impossible de démarrer le bot Telegram : {}", e.getMessage());
        }
    }

    @Override
    public void consume(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }
        String chatId = String.valueOf(update.getMessage().getChatId());
        String question = update.getMessage().getText();
        String answer;
        if (question.equals("/start")) {
            answer = "Bonjour ! Je suis l'assistant de la banque e-bank. Posez-moi une question sur les clients ou les comptes.";
        } else {
            try {
                answer = agent.chat("telegram-" + chatId, question);
            } catch (Exception e) {
                log.error("Erreur de l'agent IA", e);
                answer = "Désolé, une erreur est survenue : " + e.getMessage();
            }
        }
        for (String part : TextSplitter.split(answer, 4000)) {
            try {
                telegramClient.execute(SendMessage.builder().chatId(chatId).text(part).build());
            } catch (TelegramApiException e) {
                log.error("Envoi du message Telegram impossible : {}", e.getMessage());
            }
        }
    }

    @PreDestroy
    public void stop() throws Exception {
        if (botsApplication != null) {
            botsApplication.close();
        }
    }
}
