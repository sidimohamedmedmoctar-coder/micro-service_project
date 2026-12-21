package org.sid.ebankaiagent.telegram;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.sid.ebankaiagent.agents.CustomerAgent;
import org.sid.ebankaiagent.mcp.CreditMcpClient;
import org.sid.ebankaiagent.mcp.CreditToolException;
import org.sid.ebankaiagent.telegram.CreditConversation.Reply;
import org.sid.ebankaiagent.util.TextSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.DefaultGetUpdatesGenerator;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.TelegramUrl;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// Client Telegram du chatbot, destiné aux clients de la banque. Le compte Telegram doit d'abord être associé
// à l'identité E-Bank avec un code généré dans Angular. Les commandes fonctionnent sans le modèle ;
// les autres messages sont transmis à l'agent IA des clients.
@Component
public class TelegramBot implements LongPollingSingleThreadUpdateConsumer {
    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);
    private static final String HELP = """
            /credit : déposer une demande de crédit
            /mesdemandes : suivre mes demandes
            /annuler : abandonner la demande en cours
            Vous pouvez aussi écrire librement, par exemple : « Je voudrais emprunter 50000 DH sur 2 ans ».""";
    private static final String NOT_LINKED = """
            Votre compte Telegram n'est pas encore associé à votre compte E-Bank.
            1. Connectez-vous à l'application web E-Bank et ouvrez la page Telegram.
            2. Générez un code et envoyez-le ici : /link VOTRECODE""";

    private final CustomerAgent agent;
    private final CreditMcpClient creditClient;
    private final CreditConversation conversation;
    private final String token;
    private final URI apiUrl;
    private TelegramBotsLongPollingApplication botsApplication;
    private TelegramClient telegramClient;

    public TelegramBot(CustomerAgent agent, CreditMcpClient creditClient, CreditConversation conversation,
                       @Value("${telegram.bot.token:}") String token,
                       @Value("${telegram.api.url:https://api.telegram.org}") URI apiUrl) {
        this.agent = agent;
        this.creditClient = creditClient;
        this.conversation = conversation;
        this.token = token;
        this.apiUrl = apiUrl;
    }

    @PostConstruct
    public void start() {
        if (token.isBlank()) {
            log.info("Bot Telegram désactivé : la variable d'environnement TELEGRAM_BOT_TOKEN n'est pas définie");
            return;
        }
        try {
            int port = apiUrl.getPort() != -1 ? apiUrl.getPort() : "http".equals(apiUrl.getScheme()) ? 80 : 443;
            TelegramUrl url = TelegramUrl.builder().schema(apiUrl.getScheme()).host(apiUrl.getHost()).port(port).build();
            telegramClient = new OkHttpTelegramClient(token, url);
            botsApplication = new TelegramBotsLongPollingApplication();
            botsApplication.registerBot(token, () -> url, new DefaultGetUpdatesGenerator(), this);
            log.info("Bot Telegram démarré");
        } catch (TelegramApiException e) {
            log.error("Impossible de démarrer le bot Telegram : {}", e.getMessage());
        }
    }

    @Override
    public void consume(Update update) {
        if (update.hasCallbackQuery()) {
            onButton(update.getCallbackQuery());
        } else if (update.hasMessage() && update.getMessage().hasText()) {
            String chatId = String.valueOf(update.getMessage().getChatId());
            // Dans un groupe, les autres membres verraient les données du client
            if (!update.getMessage().isUserMessage()) {
                send(chatId, Reply.of("Pour protéger vos données, écrivez-moi en discussion privée."));
                return;
            }
            send(chatId, safely(() -> onMessage(chatId, update.getMessage().getText().strip())));
        }
    }

    private Reply onMessage(String chatId, String text) {
        List<String> words = Arrays.asList(text.split("\\s+"));
        String command = words.getFirst().toLowerCase(Locale.ROOT);
        List<String> arguments = words.subList(1, words.size());

        // /start CODE est envoyé par le lien t.me/bot?start=CODE
        if ((command.equals("/link") || command.equals("/start")) && arguments.size() == 1) {
            CreditMcpClient.LinkedCustomer customer = creditClient.link(arguments.getFirst(), chatId);
            return Reply.of("Bonjour " + customer.fullName() + ", votre compte Telegram est associé à E-Bank.\n\n" + HELP);
        }
        CreditMcpClient.LinkedCustomer customer = creditClient.linkedCustomer(chatId);
        if (!customer.linked()) {
            return Reply.of(NOT_LINKED);
        }
        switch (command) {
            case "/start", "/help", "/link":
                return Reply.of("Bonjour " + customer.fullName() + ".\n\n" + HELP);
            case "/credit":
                return conversation.start(chatId, arguments);
            case "/mesdemandes":
                return conversation.myRequests(chatId);
            default:
        }
        Reply reply = conversation.answer(chatId, text);
        if (reply != null) {
            return reply;
        }
        if (command.equals("/annuler")) {
            return Reply.of("Aucune demande en cours.");
        }
        // Message libre : l'agent IA peut préparer une demande, mais pas la confirmer
        String before = conversation.pendingDraftId(chatId);
        String answer = agent.chat(chatId, customer.customerId(), text);
        String after = conversation.pendingDraftId(chatId);
        return after != null && !after.equals(before) ? conversation.summary(chatId) : Reply.of(answer);
    }

    private void onButton(CallbackQuery query) {
        String chatId = String.valueOf(query.getMessage().getChatId());
        String[] data = query.getData().split(":", 2);
        try {
            telegramClient.execute(AnswerCallbackQuery.builder().callbackQueryId(query.getId()).build());
        } catch (TelegramApiException e) {
            log.warn("Réponse au bouton Telegram impossible : {}", e.getMessage());
        }
        send(chatId, safely(() -> "confirm".equals(data[0])
                ? conversation.confirm(chatId, data[1]) : conversation.cancel(chatId, data[1])));
    }

    // Les refus métier sont affichés tels quels ; les pannes donnent un message simple, sans détail technique
    private Reply safely(java.util.function.Supplier<Reply> action) {
        try {
            return action.get();
        } catch (CreditToolException e) {
            return Reply.of(e.getMessage());
        } catch (RuntimeException e) {
            log.error("Erreur du chatbot Telegram", e);
            return Reply.of("Désolé, le service est momentanément indisponible. Réessayez dans quelques instants.");
        }
    }

    private void send(String chatId, Reply reply) {
        List<String> parts = TextSplitter.split(reply.text(), 4000);
        for (int i = 0; i < parts.size(); i++) {
            SendMessage message = SendMessage.builder().chatId(chatId).text(parts.get(i)).build();
            if (reply.draftId() != null && i == parts.size() - 1) {
                message.setReplyMarkup(InlineKeyboardMarkup.builder().keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("Confirmer").callbackData("confirm:" + reply.draftId()).build(),
                        InlineKeyboardButton.builder().text("Annuler").callbackData("cancel:" + reply.draftId()).build()
                )).build());
            }
            try {
                telegramClient.execute(message);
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
