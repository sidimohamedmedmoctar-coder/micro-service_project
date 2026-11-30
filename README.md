# Projet Architectures Micro-services – Partie 1 : application e-bank

Application de gestion de clients et de comptes bancaires découpée en micro-services Spring Boot /
Spring Cloud.

**Technologies :** Java 21, Spring Boot 4.1, Spring Cloud 2025.1 (Gateway, Eureka, OpenFeign,
Circuit Breaker), Resilience4J, Spring Data JPA, H2, Lombok et springdoc-openapi (Swagger UI).

## Architecture

```mermaid
flowchart LR
    U["Client REST<br/>Postman / Swagger UI"] --> G[gateway-service]
    G --> C[customer-service]
    G --> E[ebank-service]
    E -- "OpenFeign + circuit breaker Resilience4J" --> C
    C & E & G -. enregistrement .-> D[("Eureka<br/>discovery-service")]
```

| Module | Port | Rôle |
|---|---|---|
| `discovery-service` | 8761 | annuaire Eureka |
| `customer-service` | 8056 | gestion des clients |
| `ebank-service` | 8057 | gestion des comptes bancaires |
| `gateway-service` | 9999 | Spring Cloud Gateway, point d'entrée unique |

## Travail réalisé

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
