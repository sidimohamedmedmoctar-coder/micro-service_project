package org.sid.ebankaiagent.discord;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import net.dv8tion.jda.api.JDA;
import net.dv8tion.jda.api.JDABuilder;
import net.dv8tion.jda.api.events.message.MessageReceivedEvent;
import net.dv8tion.jda.api.hooks.ListenerAdapter;
import net.dv8tion.jda.api.requests.GatewayIntent;
import org.sid.ebankaiagent.agents.EbankAiAgent;
import org.sid.ebankaiagent.util.TextSplitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Set;

// Client Discord du chatbot : chaque message posté dans un salon où se trouve le bot est transmis à l'agent IA.
// L'agent voit tous les clients : seuls les conseillers déclarés dans DISCORD_ADVISOR_IDS reçoivent une réponse.
@Component
public class DiscordBot extends ListenerAdapter {
    private static final Logger log = LoggerFactory.getLogger(DiscordBot.class);
    private final EbankAiAgent agent;
    private final String token;
    private final Set<String> advisorIds;
    private JDA jda;

    public DiscordBot(EbankAiAgent agent, @Value("${discord.bot.token:}") String token,
                      @Value("${discord.advisor.ids:}") Set<String> advisorIds) {
        this.agent = agent;
        this.token = token;
        this.advisorIds = advisorIds;
    }

    @PostConstruct
    public void start() {
        if (token.isBlank()) {
            log.info("Bot Discord désactivé : la variable d'environnement DISCORD_BOT_TOKEN n'est pas définie");
            return;
        }
        try {
            // MESSAGE_CONTENT doit aussi être activé dans le portail développeur Discord (onglet Bot)
            jda = JDABuilder.createLight(token,
                            GatewayIntent.GUILD_MESSAGES, GatewayIntent.DIRECT_MESSAGES, GatewayIntent.MESSAGE_CONTENT)
                    .addEventListeners(this)
                    .build();
            log.info("Bot Discord démarré");
        } catch (Exception e) {
            log.error("Impossible de démarrer le bot Discord : {}", e.getMessage());
        }
    }

    @Override
    public void onMessageReceived(MessageReceivedEvent event) {
        if (event.getAuthor().isBot()) {
            return; // ignore ses propres messages et ceux des autres bots
        }
        String question = event.getMessage().getContentDisplay();
        if (question.isBlank()) {
            return;
        }
        if (!advisorIds.contains(event.getAuthor().getId())) {
            event.getChannel().sendMessage("Accès réservé aux conseillers de la banque. Votre identifiant Discord : "
                    + event.getAuthor().getId()).queue();
            return;
        }
        String answer;
        try {
            answer = agent.chat("discord-" + event.getChannel().getId(), question);
        } catch (Exception e) {
            log.error("Erreur de l'agent IA", e);
            answer = "Désolé, une erreur est survenue : " + e.getMessage();
        }
        for (String part : TextSplitter.split(answer, 1900)) {
            event.getChannel().sendMessage(part).queue();
        }
    }

    @PreDestroy
    public void stop() {
        if (jda != null) {
            jda.shutdown();
        }
    }
}
