# Projet Architectures Micro-services : application e-bank

Application de gestion de clients et de comptes bancaires découpée en micro-services Spring Boot /
Spring Cloud (partie 1), complétée par un agent IA qui utilise les micro-services via MCP et répond
en langage naturel par REST, Telegram et Discord (partie 2).

**Technologies :** Java 21, Spring Boot 4.1, Spring Cloud 2025.1 (Gateway, Eureka, OpenFeign,
Circuit Breaker), Resilience4J, Spring Data JPA, H2, Lombok, springdoc-openapi (Swagger UI),
Spring AI 2.0 (OpenAI, MCP, mémoire de conversation), telegrambots et JDA (Discord).

## Architecture

```mermaid
flowchart LR
    U["Client REST<br/>Postman / Swagger UI"] --> G[gateway-service]
    G --> C[customer-service]
    G --> E[ebank-service]
    E -- "OpenFeign + circuit breaker Resilience4J" --> C
    C & E & G -. enregistrement .-> D[("Eureka<br/>discovery-service")]
    B["Clients du chatbot<br/>REST / Telegram / Discord"] --> A[ebank-ai-agent]
    A -- "modèle" --> O(("OpenAI"))
    A -- "client MCP" --> C
    A -- "client MCP" --> E
```

| Module | Port | Rôle |
|---|---|---|
| `discovery-service` | 8761 | annuaire Eureka |
| `customer-service` | 8056 | gestion des clients, serveur MCP |
| `ebank-service` | 8057 | gestion des comptes bancaires, serveur MCP |
| `gateway-service` | 9999 | Spring Cloud Gateway, point d'entrée unique |
| `ebank-ai-agent` | 8070 | agent IA (Spring AI) : chatbot REST, Telegram et Discord, client MCP |

## Partie 1 : micro-services, OpenFeign, Resilience4J et gateway

### 1. Service Customer-Service

Entité `Customer` (id, name, email), `CustomerRepository` (Spring Data JPA), `CustomerService` et
`CustomerRestController`. Trois clients sont enregistrés au démarrage.

| Méthode | URL | Opération |
|---|---|---|
| GET | `/customers` | liste des clients |
| GET | `/customers/{id}` | un client |
| POST | `/customers` | création d'un client |

### 2. Service EBank-Service

Entité `BankAccount` (id UUID, date, balance, type, customerId), `BankAccountRepository`,
`EbankService` et `EbankRestController`. Cinq comptes par client sont créés au démarrage.

| Méthode | URL | Opération |
|---|---|---|
| GET | `/accounts` | liste des comptes, avec leur client |
| GET | `/accounts/{id}` | un compte, avec son client |
| POST | `/accounts` | création d'un compte (id et date générés) |

La console H2 de la base des comptes est disponible sur `/h2-console`.

### 3. Communication entre les deux services avec OpenFeign

`CustomerRestClient` est un client déclaratif `@FeignClient(name = "customer-service")` qui appelle
`GET /customers/{id}`. L'adresse de customer-service est obtenue auprès d'Eureka. `EbankService`
l'utilise pour remplir le champ `customer` (non persisté) de chaque compte :

```json
{
  "id": "0e5587e5-651e-446a-ac94-13b62a7cf997",
  "balance": 23887.11,
  "type": "saving-account",
  "customerId": 1,
  "customer": { "id": 1, "name": "Mohamed", "email": "Mohamed@gmail.com" }
}
```

### 4. Fault Tolerance avec Circuit Breaker : Resilience4J

Avec `spring.cloud.openfeign.circuitbreaker.enabled=true`, chaque appel OpenFeign passe par un
circuit breaker Resilience4J. Quand customer-service ne répond pas, `CustomerRestClientFallback`
fournit une réponse de secours (client « Non disponible ») et ebank-service continue de fonctionner.

Configuration (`ebank-service/src/main/resources/application.properties`) :

| Paramètre | Valeur |
|---|---|
| Fenêtre de mesure | 5 appels |
| Seuil d'ouverture | 50 % d'échecs |
| Durée à l'état ouvert | 10 s |
| Appels de test à l'état semi-ouvert | 2 |
| Délai maximal d'un appel | 3 s |

Comportement observé lors des tests, en arrêtant puis en relançant customer-service :

1. customer-service arrêté : `GET /accounts` répond toujours (HTTP 200), avec le client
   « Non disponible » pour chaque compte.
2. Après 5 appels en échec (taux d'échec de 60 %), le circuit passe à l'état `OPEN` : les appels
   suivants ne contactent plus customer-service et la réponse arrive en 0,03 s au lieu de 6,2 s.
3. customer-service relancé : après 10 s, le circuit passe à `HALF_OPEN`, les appels de test
   réussissent, puis il revient à `CLOSED` et les comptes retrouvent leur vrai client.

L'état du circuit est visible sur `/actuator/circuitbreakers` et ses transitions sur
`/actuator/circuitbreakerevents`.

### 5. Gateway

`gateway-service` (Spring Cloud Gateway) est le point d'entrée unique, sur le port 9999 :

| Type | Chemin | Destination |
|---|---|---|
| Route statique | `/customers/**` | `lb://CUSTOMER-SERVICE` |
| Route statique | `/accounts/**` | `lb://EBANK-SERVICE` |
| Route dynamique | `/customer-service/**`, `/ebank-service/**` | service Eureka du même nom |

Le préfixe `lb://` fait résoudre l'adresse des services par Eureka, avec répartition de charge. Les
routes dynamiques sont créées automatiquement pour chaque service enregistré (`discovery.locator`).

### 6. Discovery Service

`discovery-service` (`@EnableEurekaServer`, port 8761). customer-service, ebank-service et
gateway-service s'y enregistrent au démarrage.

### 7. Tests avec un client REST et Swagger UI

Les endpoints ont été testés directement sur chaque service et à travers la gateway
(`http://localhost:9999/customers`, `http://localhost:9999/accounts`).

La documentation OpenAPI est générée par springdoc :

| Service | Swagger UI | Description JSON |
|---|---|---|
| customer-service | `http://localhost:8056/swagger-ui.html` | `http://localhost:8056/v3/api-docs` |
| ebank-service | `http://localhost:8057/swagger-ui.html` | `http://localhost:8057/v3/api-docs` |

## Partie 2 : agent IA, MCP et chatbots

### 8. Agent IA basé sur Spring AI

Module `ebank-ai-agent`. La classe `agents/EbankAiAgent` construit un `ChatClient` Spring AI relié à
un modèle OpenAI, avec :

- un message système qui décrit le rôle d'assistant de la banque et interdit d'inventer des données ;
- les outils des micro-services, reçus via MCP (`defaultTools(tools)`) ;
- une mémoire de conversation : `MessageChatMemoryAdvisor` et, comme demandé pour Spring Boot 4, un
  `ChatMemory.CONVERSATION_ID` passé à chaque requête. Chaque utilisateur a sa propre conversation
  (`C1` par défaut en REST, une par discussion Telegram et une par salon Discord).

La clé OpenAI est lue dans la variable d'environnement `OPENAI_API_KEY` : elle n'apparaît ni dans le
code ni dans le dépôt. Si cette variable n'est pas définie, l'agent le signale dès son démarrage.

### 9. Exposition des fonctionnalités des micro-services via MCP

customer-service et ebank-service sont aussi des serveurs MCP (`spring-ai-starter-mcp-server-webmvc`,
transport SSE sur `/sse`). Leurs méthodes annotées `@Tool` sont publiées comme outils MCP par un
`MethodToolCallbackProvider` :

| Serveur MCP | Outil | Rôle |
|---|---|---|
| `customer-mcp-server` (8056) | `getAllCustomers` | liste des clients |
| | `getCustomerById(id)` | un client |
| `ebank-mcp-server` (8057) | `getAllBankAccounts` | liste des comptes, avec leur client |
| | `getBankAccountById(id)` | un compte, avec son client |
| | `getBankAccountsByCustomerId(customerId)` | comptes d'un client |

### 10. Tests des micro-services via un client MCP

L'agent contient un client MCP (`spring-ai-starter-mcp-client`). Deux endpoints permettent de le
tester sans passer par le modèle :

- `GET /tools` : les 5 outils découverts sur les deux serveurs MCP ;
- `GET /tools/{nom}?args={...}` : appel direct d'un outil. Par exemple, `getBankAccountsByCustomerId`
  avec `{"customerId":2}` renvoie les 5 comptes de la cliente Imane, avec son nom récupéré par
  ebank-service via OpenFeign.

### 11. Connexion du chatbot aux micro-services avec MCP

Le fichier `application.properties` de l'agent déclare les deux serveurs MCP :

```properties
spring.ai.mcp.client.sse.connections.customer-service.url=http://localhost:8056
spring.ai.mcp.client.sse.connections.ebank-service.url=http://localhost:8057
```

Spring AI en fait un `ToolCallbackProvider` injecté dans `EbankAiAgent`. Le modèle choisit lui-même
les outils à appeler : pour « Quels sont les comptes de Mohamed ? », il peut retrouver son
identifiant avec `getAllCustomers`, puis appeler `getBankAccountsByCustomerId`.

### 12. Client REST

`GET /chat?query=...` renvoie la réponse de l'agent en texte. Le paramètre facultatif
`conversationId` (`C1` par défaut) choisit la mémoire de conversation utilisée. En cas d'erreur (clé
OpenAI invalide, quota dépassé…), la cause est renvoyée en texte avec le statut 500, au lieu de la page
d'erreur générique.

### 13. Client Telegram

`telegram/TelegramBot` (bibliothèque telegrambots 10, mode *long polling*) transmet chaque message
reçu par le bot à l'agent et renvoie sa réponse. Le jeton du bot, fourni par BotFather, est lu dans
la variable d'environnement `TELEGRAM_BOT_TOKEN` ; sans elle, le bot reste désactivé.

### 14. Client Discord

`discord/DiscordBot` (bibliothèque JDA 6) répond aux messages des salons où se trouve le bot. Le
jeton est lu dans la variable d'environnement `DISCORD_BOT_TOKEN`, et l'intention privilégiée
*Message Content* doit être activée dans le portail développeur Discord.
