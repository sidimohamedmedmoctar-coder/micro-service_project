# Projet Architectures Micro-services : application e-bank

Application bancaire découpée en micro-services Spring Boot / Spring Cloud (partie 1), complétée par un
agent IA qui utilise les micro-services via MCP (partie 2), puis par les demandes de crédit, l'analyse
temps réel avec Kafka Streams, la sécurité Keycloak et un frontend Angular (partie 3).

**Technologies :** Java 21, Spring Boot 4.1, Spring Cloud 2025.1 (Gateway, Eureka, Config, OpenFeign,
Circuit Breaker, Stream), Resilience4J, Kafka Streams, Spring Security (OAuth 2.0), Keycloak 19,
Spring Data JPA, H2, springdoc-openapi, Spring AI 2.0 (OpenAI, MCP), telegrambots, JDA, Angular 21.

## Sommaire

- [Démonstration](#démonstration)
- [Architecture](#architecture)
- [Lancer le projet](#lancer-le-projet)
  - [Comptes de démonstration](#comptes-de-démonstration)
- [Scénarios de test](#scénarios-de-test)
  - [Résultats en images](#résultats-en-images)
- [Partie 1 : micro-services, OpenFeign, Resilience4J et gateway](#partie-1--micro-services-openfeign-resilience4j-et-gateway)
  - [1. Service Customer-Service](#1-service-customer-service)
  - [2. Service EBank-Service](#2-service-ebank-service)
  - [3. Communication entre les deux services avec OpenFeign](#3-communication-entre-les-deux-services-avec-openfeign)
  - [4. Fault Tolerance avec Circuit Breaker : Resilience4J](#4-fault-tolerance-avec-circuit-breaker--resilience4j)
  - [5. Gateway](#5-gateway)
  - [6. Discovery Service](#6-discovery-service)
  - [7. Tests avec un client REST et Swagger UI](#7-tests-avec-un-client-rest-et-swagger-ui)
- [Partie 2 : agent IA, MCP et chatbots](#partie-2--agent-ia-mcp-et-chatbots)
  - [8. Agent IA basé sur Spring AI](#8-agent-ia-basé-sur-spring-ai)
  - [9. Exposition des fonctionnalités des micro-services via MCP](#9-exposition-des-fonctionnalités-des-micro-services-via-mcp)
  - [10. Tests des micro-services via un client MCP](#10-tests-des-micro-services-via-un-client-mcp)
  - [11. Connexion du chatbot aux micro-services avec MCP](#11-connexion-du-chatbot-aux-micro-services-avec-mcp)
  - [12. Client REST](#12-client-rest)
  - [13. Client Telegram](#13-client-telegram)
  - [14. Client Discord](#14-client-discord)
- [Partie 3 : crédit, temps réel, sécurité et Angular](#partie-3--crédit-temps-réel-sécurité-et-angular)
  - [15. Sécurité avec Keycloak](#15-sécurité-avec-keycloak)
  - [16. Microservice de demandes de crédit](#16-microservice-de-demandes-de-crédit)
  - [17. Dépôt par Telegram via MCP](#17-dépôt-par-telegram-via-mcp)
  - [18. Analyse temps réel avec Kafka Streams](#18-analyse-temps-réel-avec-kafka-streams)
  - [19. Frontend Angular](#19-frontend-angular)
  - [20. Gateway et configuration centralisée](#20-gateway-et-configuration-centralisée)
  - [21. Extension : suivi des demandes via Telegram](#21-extension--suivi-des-demandes-via-telegram)

## Démonstration

Un client dépose une demande de crédit, un conseiller la traite, puis le tableau de bord suit les
opérations bancaires en temps réel :

![Démonstration du projet E-Bank](captures/demo.gif)

## Architecture

```mermaid
flowchart LR
    subgraph web["Dépôt 1 : application web"]
        CL["Client"] & CO["Conseiller"] --> NG["ebank-angular"]
    end
    subgraph tg["Dépôt 2 : Telegram"]
        CT["Client"] --> T["Telegram Bot API"]
    end
    KC{{"Keycloak<br/>ebank-realm"}}
    NG -. "connexion OpenID Connect" .-> KC
    NG -- "requêtes + jeton" --> G["gateway-service"]
    G --> C["customer-service"]
    G --> E["ebank-service"]
    G --> CR["credit-service"]
    G --> AN["analytics-service"]
    G --> A["ebank-ai-agent<br/>chatbot IA"]
    T <--> A
    A -- "modèle" --> O(("LLM"))
    A == "MCP Streamable HTTP<br/>dépôt et suivi" ==> CR
    A == "MCP" ==> C & E
    A -. "jeton du compte de service" .-> KC
    G & C & E & CR & AN -. "vérification des jetons" .-> KC
    E -- "OpenFeign + Resilience4J" --> C
    AN -- "OpenFeign" --> CR
    E -- "opérations" --> K[["Kafka<br/>bank-operations"]]
    K -- "Kafka Streams" --> AN
    CR --> DB[("BD Crédit")]
```

Tous les services s'enregistrent dans Eureka (`discovery-service`) et lisent leur configuration commune
dans `config-service`. Keycloak signe les jetons : la gateway et chaque micro-service les vérifient.

| Module | Port | Rôle |
|---|---|---|
| `config-service` | 8888 | Spring Cloud Config, lit le dossier `config-repo` |
| `discovery-service` | 8761 | annuaire Eureka |
| `customer-service` | 8056 | gestion des clients, serveur MCP |
| `ebank-service` | 8057 | comptes et opérations, serveur MCP, publication dans Kafka |
| `credit-service` | 8058 | demandes de crédit, association Telegram, serveur MCP |
| `analytics-service` | 8059 | analyse temps réel avec Kafka Streams |
| `gateway-service` | 9999 | Spring Cloud Gateway, point d'entrée unique |
| `ebank-ai-agent` | 8070 | agent IA : assistant du conseiller et chatbot Telegram, client MCP |
| `ebank-angular` | 4200 | frontend Angular |
| `keycloak/ebank-realm.json` | 8080 | realm importé dans Keycloak : rôles, clients et comptes de démonstration |

## Lancer le projet

Prérequis : JDK 21 (variable `JAVA_HOME`), Maven, Node.js 22, Keycloak 19 et Kafka 3.9. Les commandes
sont écrites pour PowerShell. Remplacer `C:\keycloak-19.0.3` et `C:\kafka` par vos dossiers.

**1. Keycloak**, avec le realm du projet (importé au premier démarrage seulement) :

```powershell
New-Item -ItemType Directory -Force C:\keycloak-19.0.3\data\import
Copy-Item keycloak\ebank-realm.json C:\keycloak-19.0.3\data\import\
$env:JAVA_OPTS_APPEND="-Dnet.bytebuddy.experimental=true"   # nécessaire à Keycloak 19 avec Java 21
C:\keycloak-19.0.3\bin\kc.bat start-dev --import-realm
```

**2. Kafka**, dans deux autres terminaux :

```powershell
C:\kafka\bin\windows\zookeeper-server-start.bat C:\kafka\config\zookeeper.properties
```

```powershell
$env:KAFKA_HEAP_OPTS="-Xmx256m -Xms256m"
C:\kafka\bin\windows\kafka-server-start.bat C:\kafka\config\server.properties
```

**3. Micro-services**, depuis la racine du projet. Les clés sont facultatives : sans elles, l'assistant IA
ou le bot Telegram ne répondent pas, le reste fonctionne.

```powershell
$env:OPENAI_API_KEY="..."
$env:TELEGRAM_BOT_TOKEN="..."
powershell -ExecutionPolicy Bypass -File .\demarrer.ps1
```

Le script compile les services, puis les démarre dans l'ordre, chacun dans sa fenêtre. Ils peuvent aussi
être lancés depuis IntelliJ, en commençant par `config-service` et `discovery-service`.

**4. Frontend Angular** :

```powershell
cd ebank-angular
npm install
npm start
```

L'application est disponible sur `http://localhost:4200`, environ une minute après le démarrage des
services (délai d'enregistrement dans Eureka).

### Comptes de démonstration

| Utilisateur | Mot de passe | Rôle | Client e-bank |
|---|---|---|---|
| `client1` | `1234` | CLIENT | 1 (Mohamed) |
| `client2` | `1234` | CLIENT | 2 (Imane) |
| `conseiller1` | `1234` | CONSEILLER | |

Ces comptes et le secret du client `ebank-chatbot` ne servent qu'au développement. Le secret peut être
remplacé avec la variable d'environnement `CHATBOT_CLIENT_SECRET`.

## Scénarios de test

| N° | Étapes | Résultat attendu |
|---|---|---|
| 1 | `client1`, page **Mes demandes** : 50000 DH sur 24 mois, Continuer, Confirmer | référence `CR-…`, statut « En attente » |
| 2 | `client1`, page **Telegram** : générer un code, puis l'envoyer au bot avec `/link CODE` | le bot confirme l'association |
| 3 | Sur Telegram : `/credit`, `80000`, `36`, puis bouton Confirmer | récapitulatif, puis référence ; la demande apparaît dans **Mes demandes** avec le canal Telegram |
| 4 | Sur Telegram : `/credit`, `70000`, puis abandonner ou `/annuler` | aucune demande créée |
| 5 | `conseiller1`, page **Demandes** : traiter la demande Telegram avec un motif | statut mis à jour, bouton « Traiter » retiré |
| 6 | `conseiller1`, **Tableau de bord**, avec et sans période | nombres par statut et délai moyen à jour, les deux canaux sont comptés |
| 7 | Sur Telegram : `/mesdemandes` (extension) | statut et motif de chaque demande du client |
| 8 | `conseiller1`, **Clients et comptes** : enregistrer des opérations, puis ouvrir le tableau de bord | nombre d'opérations, débits et crédits mis à jour sans recharger la page |
| 9 | Accès interdits (ci-dessous) | statuts 401, 403 et 409 |

Le client Keycloak `ebank-test` permet d'obtenir un jeton hors navigateur pour vérifier les droits de l'API :

```powershell
function Get-Jeton($u) { (Invoke-RestMethod -Method Post http://localhost:8080/realms/ebank-realm/protocol/openid-connect/token -Body @{grant_type="password";client_id="ebank-test";username=$u;password="1234"}).access_token }
$client2 = Get-Jeton client2
curl.exe -i -H "Authorization: Bearer $client2" http://localhost:9999/credit-requests/REFERENCE_DE_CLIENT1
curl.exe -i -H "Authorization: Bearer $client2" http://localhost:9999/analytics/credits
curl.exe -i http://localhost:9999/credit-requests
```

| Requête | Statut |
|---|---|
| `client2` consulte une demande de `client1` | 403 |
| un client ouvre le tableau de bord (`/analytics/**`, `/credit-requests/stats`) ou décide | 403 |
| un client appelle directement un serveur MCP (`/mcp`) | 403 |
| requête sans jeton | 401 |
| seconde décision sur une demande traitée | 409 |

`mvn test` dans `credit-service` et `ebank-ai-agent` rejoue ces règles automatiquement.

### Résultats en images

**Scénario 1 : dépôt depuis Angular**

![Récapitulatif à confirmer avant le dépôt](captures/depot-confirmation.png)

*Récapitulatif à confirmer avant le dépôt*

![Demande enregistrée avec sa référence, statut « En attente »](captures/depot-reference.png)

*Demande enregistrée avec sa référence, statut « En attente »*

**Scénario 2 : association du compte Telegram**

![Code personnel à envoyer au bot, valable 10 minutes et utilisable une seule fois](captures/telegram-code.png)

*Code personnel à envoyer au bot, valable 10 minutes et utilisable une seule fois*

**Scénarios 3 et 5 : traitement par le conseiller**

![Décision avec un motif obligatoire](captures/conseiller-decision.png)

*Décision avec un motif obligatoire*

![Demandes des deux canaux : la deuxième a été déposée avec le bot Telegram](captures/conseiller-demandes.png)

*Demandes des deux canaux : la deuxième a été déposée avec le bot Telegram*

![Le client voit la décision et son motif](captures/client-suivi.png)

*Le client voit la décision et son motif*

**Scénarios 6 et 8 : opérations et tableau de bord**

![Enregistrement d’une opération bancaire](captures/operation-compte.png)

*Enregistrement d’une opération bancaire*

![Indicateurs de crédit et analyse des opérations avec Kafka Streams](captures/tableau-de-bord.png)

*Indicateurs de crédit et analyse des opérations avec Kafka Streams*

![Comptes et opérations vus par le client](captures/client-comptes.png)

*Comptes et opérations vus par le client*

**Scénario 9 : seconde décision refusée**

```json
{
  "title": "Conflict",
  "status": 409,
  "detail": "Cette demande a déjà été traitée : sa décision est conservée",
  "instance": "/credit-requests/CR-2026-AP6DKE/decision"
}
```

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

Les routes ajoutées dans la partie 3 sont décrites au point 20.

### 6. Discovery Service

`discovery-service` (`@EnableEurekaServer`, port 8761). Tous les services
s'y enregistrent au démarrage.

![Services enregistrés dans Eureka](captures/eureka.png)

*Services enregistrés dans Eureka*

### 7. Tests avec un client REST et Swagger UI

Les endpoints ont été testés directement sur chaque service et à travers la gateway
(`http://localhost:9999/customers`, `http://localhost:9999/accounts`).

La documentation OpenAPI est générée par springdoc :

| Service | Swagger UI | Description JSON |
|---|---|---|
| customer-service | `http://localhost:8056/swagger-ui.html` | `http://localhost:8056/v3/api-docs` |
| ebank-service | `http://localhost:8057/swagger-ui.html` | `http://localhost:8057/v3/api-docs` |

![Swagger UI de customer-service](captures/swagger-customer.png)

*Swagger UI de customer-service*

![Swagger UI de ebank-service](captures/swagger-ebank.png)

*Swagger UI de ebank-service*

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
transport Streamable HTTP sur `/mcp`). Leurs méthodes annotées `@Tool` sont publiées comme outils MCP par un
`MethodToolCallbackProvider` :

| Serveur MCP | Outil | Rôle |
|---|---|---|
| `customer-mcp-server` (8056) | `getAllCustomers` | liste des clients |
| | `getCustomerById(id)` | un client |
| `ebank-mcp-server` (8057) | `getAllBankAccounts` | liste des comptes, avec leur client |
| | `getBankAccountById(id)` | un compte, avec son client |
| | `getBankAccountsByCustomerId(customerId)` | comptes d'un client |

### 10. Tests des micro-services via un client MCP

L'agent contient un client MCP (`spring-ai-starter-mcp-client`). Deux endpoints, réservés au
conseiller depuis la partie 3, permettent de le tester sans passer par le modèle :

- `GET /tools` : les 5 outils découverts sur les deux serveurs MCP ;
- `GET /tools/{nom}?args={...}` : appel direct d'un outil. Par exemple, `getBankAccountsByCustomerId`
  avec `{"customerId":2}` renvoie les 5 comptes de la cliente Imane, avec son nom récupéré par
  ebank-service via OpenFeign.

Réponse obtenue pour `getCustomerById` avec `{"id":2}` :

```json
[{ "text": "{\"id\":2,\"name\":\"Imane\",\"email\":\"Imane@gmail.com\"}" }]
```

### 11. Connexion du chatbot aux micro-services avec MCP

Le fichier `application.properties` de l'agent déclare les deux serveurs MCP :

```properties
spring.ai.mcp.client.streamable-http.connections.customer-service.url=http://localhost:8056
spring.ai.mcp.client.streamable-http.connections.ebank-service.url=http://localhost:8057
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

`telegram/TelegramBot` (bibliothèque telegrambots 10, mode *long polling*) reçoit les messages du bot.
Depuis la partie 3, il est destiné aux clients et ne donne accès qu'à leurs propres données (point 17). Le jeton du bot, fourni par BotFather, est lu dans
la variable d'environnement `TELEGRAM_BOT_TOKEN` ; sans elle, le bot reste désactivé.

### 14. Client Discord

`discord/DiscordBot` (bibliothèque JDA 6) répond aux messages des salons où se trouve le bot.
L'agent voyant tous les clients, seuls les identifiants Discord listés dans `DISCORD_ADVISOR_IDS`
(séparés par des virgules) obtiennent une réponse. Le
jeton est lu dans la variable d'environnement `DISCORD_BOT_TOKEN`, et l'intention privilégiée
*Message Content* doit être activée dans le portail développeur Discord.

## Partie 3 : crédit, temps réel, sécurité et Angular

### 15. Sécurité avec Keycloak

Angular connecte l'utilisateur avec OpenID Connect (Authorization Code + PKCE) et joint le jeton d'accès
à chaque requête. La gateway et tous les micro-services métier sont des serveurs de ressources OAuth 2.0
(`security/SecurityConfig`) : ils vérifient la signature du jeton et transforment les rôles du realm en
autorités Spring Security. Les droits sont contrôlés côté serveur avec `@PreAuthorize`.

| Rôle | Droits |
|---|---|
| `CLIENT` | déposer une demande, voir ses demandes, ses comptes et sa fiche, associer son compte Telegram |
| `CONSEILLER` | voir et traiter toutes les demandes, tableau de bord, clients, comptes, opérations, assistant IA |
| `CHATBOT` | compte de service du chatbot, seul autorisé sur les endpoints `/mcp` |

Le propriétaire d'une demande est toujours l'identifiant (`sub`) du jeton, jamais une valeur envoyée par
le navigateur. Les appels OpenFeign transmettent le jeton de l'utilisateur au service appelé.

![Page de connexion Keycloak du realm E-Bank](captures/connexion-keycloak.png)

*Page de connexion Keycloak du realm E-Bank*

### 16. Microservice de demandes de crédit

`credit-service` a sa propre base H2, conservée dans `credit-service/data`.

| Méthode | URL | Rôle | Opération |
|---|---|---|---|
| POST | `/credit-requests` | CLIENT | dépôt (montant, durée), renvoie la référence |
| GET | `/credit-requests/mine` | CLIENT | demandes du client connecté |
| GET | `/credit-requests/{reference}` | propriétaire ou CONSEILLER | une demande |
| GET | `/credit-requests?from=&to=&status=` | CONSEILLER | recherche |
| PUT | `/credit-requests/{reference}/decision` | CONSEILLER | `ACCEPTED` ou `REJECTED`, avec un motif |
| GET | `/credit-requests/stats?from=&to=` | CONSEILLER | indicateurs sur la période de dépôt |
| POST, GET, DELETE | `/telegram-links/...` | CLIENT | association du compte Telegram |

Une demande traitée garde sa décision : une seconde décision est refusée (409), et un verrou optimiste
(`@Version`) protège de deux décisions simultanées. Les limites de montant et de durée viennent de
`config-repo/credit-service.properties` et s'appliquent aux deux canaux.

### 17. Dépôt par Telegram via MCP

1. Le client connecté génère un code dans Angular : 8 caractères, valable 10 minutes, à usage unique.
2. Il l'envoie au bot avec `/link CODE`. credit-service associe la discussion à son identité Keycloak.
3. Le bot recueille le montant et la durée, par questions (`/credit`), en une fois (`/credit 80000 36`)
   ou en langage naturel avec l'agent IA.
4. Il affiche un récapitulatif avec les boutons Confirmer et Annuler.
5. À la confirmation seulement, il appelle l'outil MCP `submitCreditRequest` et affiche la référence.

Le brouillon reste dans la mémoire du bot pendant 10 minutes : un échange interrompu ne crée rien. Chaque
confirmation porte un identifiant unique, donc un double clic ne crée pas deux demandes.

L'agent IA des clients (`agents/CustomerAgent`) peut préparer une demande, mais pas la confirmer. Il ne
choisit pas non plus le client : l'identifiant de la discussion est ajouté par le code du bot.

| Outil MCP de credit-service | Rôle |
|---|---|
| `linkTelegramAccount`, `getLinkedCustomer` | association du compte Telegram |
| `checkCreditRequest` | vérifie montant et durée sans enregistrer |
| `submitCreditRequest` | dépose la demande confirmée |
| `getMyCreditRequests` | demandes du client et leur statut |

### 18. Analyse temps réel avec Kafka Streams

ebank-service enregistre une opération avec `POST /accounts/{id}/operations`, puis publie un événement
dans le topic `bank-operations` (`StreamBridge`), une fois la transaction validée. Si Kafka est arrêté,
l'opération est quand même enregistrée ; l'événement peut alors manquer dans les statistiques.

`analytics-service` regroupe les événements par compte et par fenêtre d'une minute : nombre
d'opérations, cumul des débits et des crédits. Le résultat est lu dans un *state store*, conservé un jour.
`GET /analytics/operations/stream` l'envoie toutes les 2 secondes à Angular (Server-Sent Events).
`GET /analytics/credits` fournit les indicateurs de crédit, obtenus de credit-service avec OpenFeign.

### 19. Frontend Angular

`ebank-angular` : composants autonomes, signaux, `keycloak-js`, intercepteur HTTP pour le jeton et gardes
de routes par rôle.

| Espace | Pages |
|---|---|
| Client | Mes demandes (dépôt et suivi), Mes comptes, Telegram |
| Conseiller | Tableau de bord, Demandes, Clients et comptes, Assistant IA |

### 20. Gateway et configuration centralisée

Routes ajoutées : `/credit-requests/**` et `/telegram-links/**` vers credit-service, `/analytics/**` vers
analytics-service, `/chat/**` et `/tools/**` vers l'agent. CORS n'autorise que `http://localhost:4200`.

`config-service` sert les fichiers de `config-repo` : adresses de Keycloak et de Kafka, règles du crédit.
Son usage est facultatif (`optional:configserver:`) : chaque service garde des valeurs locales.

### 21. Extension : suivi des demandes via Telegram

`/mesdemandes`, ou une question en langage naturel, appelle l'outil MCP `getMyCreditRequests`. Le client
voit la référence, le montant, le canal, le statut et le motif de ses propres demandes seulement.
