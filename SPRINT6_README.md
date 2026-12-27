# INPT Cloud Platform — Sprint 6 : Authentification Fédérée OAuth2/OIDC (Google & GitHub) & Hybridation de Session

> **Projet d'Innovation — Institut National des Postes et Télécommunications (INPT, Rabat)**  
> **Étudiant :** Yahya ASLOUNE  
> **Encadrantes :** Pr. Safae DAHMANI & Pr. Kaouthar BOUSSELAM  
> **Branche de Référence :** `main` | **Dépôt :** [AslouneYahya/cloud-platform-inpt](https://github.com/AslouneYahya/cloud-platform-inpt)

---

## 🎯 Résumé Exécutif du Sprint 6

Le **Sprint 6** modernise la couche d'authentification d'**INPT Cloud Platform** en ajoutant la connexion fédérée **OAuth 2.0 / OpenID Connect (Google Sign-In & GitHub Sign-In)** tout en préservant intégralement la connexion locale historique (**Argon2id + Bucket4j + Redis 7**) et ses contrats API (`/api/auth/register`, `/login`, `/logout`, `/me`).

Bilan de l'itération ([`BACKLOG.md`](BACKLOG.md)) :
* ✅ **US6.1 — Google Sign-In (OAuth2 / OIDC) :** validation de l'email vérifié (`email_verified`), identité persistée par sujet fournisseur (`OAuthIdentity`) sous PostgreSQL 16 (UUIDv7).
* ✅ **US6.2 — GitHub Sign-In (OAuth2) :** résolution sécurisée de l'email principal vérifié via `https://api.github.com/user/emails` (`GitHubOAuth2UserService`).
* ✅ **US6.3 — Fédération Unifiée & Liaison Explicite :** boutons accessibles sur [`LoginPage.jsx`](frontend/src/pages/LoginPage.jsx), gestion des fournisseurs liés sur [`DashboardPage.jsx`](frontend/src/pages/DashboardPage.jsx), pont de session `USER_ID` sous Redis 7 et politique anti-prise de contrôle (*pas de liaison silencieuse par simple correspondance d'email*).
* ✅ **US6.4 — Validation Complète :** **27/27 tests Maven** dans Docker, build production Vite (`vite build`) et tests bout-en-bout réels avec Google & GitHub sur `https://localhost`.

---

## 🏗️ Architecture OAuth2 Hybride & Pont de Session Redis 7

Tous les endpoints OAuth2 sont placés sous `/api/auth/**` afin de traverser sans modification les proxys existants (**Nginx TLS** et **Vite Dev Proxy**). Lors du callback, `OAuth2AuthenticationSuccessHandler` relie l'identité externe à un compte `User` et écrit l'attribut de session `USER_ID` attendu par `GET /api/auth/me` et `VmController`.

```mermaid
sequenceDiagram
    autonumber
    actor User as Utilisateur (Navigateur)
    participant UI as React SPA (LoginPage / Dashboard)
    participant Nginx as Nginx TLS (:443)
    participant Spring as Spring Security 6 OAuth2
    participant Provider as Google OIDC / GitHub OAuth2
    participant DB as PostgreSQL 16 (users + oauth_identities)
    participant Redis as Redis 7 (Session USER_ID)

    User->>UI: Clic sur "Continue with Google" / "Continue with GitHub"
    UI->>Nginx: GET /api/auth/oauth2/authorization/{provider}
    Nginx->>Spring: OAuth2ProviderAvailabilityFilter -> Redirect 302
    Spring-->>User: Redirection vers écran de consentement Google / GitHub
    User->>Provider: Authentification & Consentement
    Provider-->>Nginx: GET /api/auth/login/oauth2/code/{provider}?code=...&state=...
    Nginx->>Spring: Échange code -> token + récupération profil vérifié
    Spring->>DB: Recherche (provider, provider_subject)
    alt Nouvel utilisateur (email non utilisé localement)
        Spring->>DB: Création User (ACTIVE) + OAuthIdentity
        Spring->>Redis: Écriture USER_ID en session (SameSite=Lax)
        Spring-->>User: 302 -> /dashboard?oauth=success
    else Email déjà présent sur compte local non lié
        Spring-->>User: 302 -> /login?oauth=link-required (Zéro session créée)
    end
```

---

## ✅ Ce qui a été implémenté dans le Sprint 6

### 1. Backend Spring Boot 3.3 / Spring Security 6 (`backend/`)
* **Dépendance & Configuration Externalisée :**
  * Ajout de `spring-boot-starter-oauth2-client` dans [`backend/pom.xml`](backend/pom.xml).
  * Configuration dynamique dans [`OAuth2ClientConfiguration.java`](backend/src/main/java/ma/inpt/cloud/config/OAuth2ClientConfiguration.java) et [`ConfigurableClientRegistrationRepository.java`](backend/src/main/java/ma/inpt/cloud/config/ConfigurableClientRegistrationRepository.java) : un fournisseur n'est enregistré que si son `client-id` et son `client-secret` sont fournis via variables d'environnement ([`application.yml`](backend/src/main/resources/application.yml), [`docker-compose.yml`](docker-compose.yml), [`.env.example`](.env.example)), permettant à l'authentification locale de démarrer même sans secrets OAuth.
* **Persistance des Identités Externes :**
  * Entité [`OAuthIdentity.java`](backend/src/main/java/ma/inpt/cloud/user/OAuthIdentity.java) (`oauth_identities`) avec contraintes d'unicité `(provider, provider_subject)` et `(user_id, provider)` et clé primaire UUIDv7.
  * Repository [`OAuthIdentityRepository.java`](backend/src/main/java/ma/inpt/cloud/user/OAuthIdentityRepository.java).
* **Logique Métier & Sécurité Anti-Takeover :**
  * [`OAuthAccountService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthAccountService.java) :
    * Crée un compte `ACTIVE` (avec hash aléatoire inutilisable) au premier sign-in vérifié si l'email n'existe pas encore.
    * **Refuse toute liaison silencieuse** si l'email existe déjà sur un compte local (`OAuthAccountLinkRequiredException` → `/login?oauth=link-required`).
    * Exige une session locale authentifiée avant d'accepter une liaison explicite (`POST /api/auth/link/{provider}` via [`OAuthLinkController.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthLinkController.java)).
    * Refuse tout conflit si l'identité externe appartient déjà à un autre compte (`OAuthIdentityConflictException`).
  * [`GitHubOAuth2UserService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserService.java) : interroge `https://api.github.com/user/emails` et n'accepte que l'adresse `primary=true && verified=true`.
  * [`OAuth2ProviderAvailabilityFilter.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2ProviderAvailabilityFilter.java) : intercepte les appels vers un fournisseur non configuré ou inconnu avant la chaîne OAuth2 pour rediriger proprement (`/login?oauth=unavailable`) sans erreur 500.
  * [`OAuth2AuthenticationSuccessHandler.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandler.java) & [`OAuth2AuthenticationFailureHandler.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationFailureHandler.java) : pont vers l'attribut de session Redis `USER_ID` et nettoyage strict en cas d'échec/annulation.

### 2. Frontend React 18 (`frontend/`)
* [`auth.js`](frontend/src/api/auth.js) : ajout de `getOAuthStatus()` et `beginOAuthLink(provider)`.
* [`LoginPage.jsx`](frontend/src/pages/LoginPage.jsx) : conservation stricte du formulaire email/mot de passe et des messages anti-énumération ; ajout des boutons accessibles (`Continue with Google`, `Continue with GitHub`, focus clavier visible WCAG 2.1 AA) et de la gestion des états de retour (`?oauth=link-required`, `?oauth=unavailable`, `?oauth=failed`).
* [`DashboardPage.jsx`](frontend/src/pages/DashboardPage.jsx) : affichage des bannières de confirmation OAuth et de la carte **`Connected Sign-In Providers`** permettant de voir les fournisseurs liés (`Linked`) et de déclencher la liaison explicite (`Link Google` / `Link GitHub`).

### 3. Suite de Tests Automatisés Validée (27 / 27 Maven + 19 / 19 Python)
* [`AuthControllerRegressionTest.java`](backend/src/test/java/ma/inpt/cloud/auth/AuthControllerRegressionTest.java) (**3/3**) : non-régression complète de `/register`, `/login`, `/logout`, `/me`.
* [`OAuthFlowWebMvcTest.java`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuthFlowWebMvcTest.java) (**4/4**) : redirections Google/GitHub, non-exposition des secrets dans `/api/auth/oauth/status`, garde 401 et intention de liaison.
* [`UnconfiguredOAuthWebMvcTest.java`](backend/src/test/java/ma/inpt/cloud/auth/oauth/UnconfiguredOAuthWebMvcTest.java) (**1/1**) : comportement sûr sans identifiants OAuth.
* [`OAuthAccountServiceTest.java`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuthAccountServiceTest.java) (**5/5**) : création 1er login, refus liaison silencieuse, résolution stable par sujet, conflits.
* [`GitHubOAuth2UserServiceTest.java`](backend/src/test/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserServiceTest.java) (**3/3**) : sélection email `primary+verified`, rejet email non vérifié, gestion erreurs API.
* [`OAuth2AuthenticationSuccessHandlerTest.java`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandlerTest.java) (**7/7**) & [`OAuth2AuthenticationFailureHandlerTest.java`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationFailureHandlerTest.java) (**2/2**).
* [`OAuth2ClientConfigurationTest.java`](backend/src/test/java/ma/inpt/cloud/config/OAuth2ClientConfigurationTest.java) (**2/2**).

---

## 📸 Galerie de Preuves & Démonstration Visuelle (Sprint 6)

Les 5 captures ci-dessous documentent la vérification complète en conditions réelles sur `https://localhost` avec des applications OAuth réelles **Google Cloud** et **GitHub**.

---

### Capture 1 : Page de Connexion Unifiée (Argon2id + Google + GitHub)

![Page de connexion unifiée avec Google et GitHub](<screenshots/sprint6/updated dashboard.png>)

* **Fichier :** [`screenshots/sprint6/updated dashboard.png`](<screenshots/sprint6/updated dashboard.png>)
* **Interface :** `https://localhost/login`
* **Éléments Clés Vérifiés :**
  * Conservation à l'identique du branding INPT et du formulaire classique (**Email address**, **Password**, **Sign in**).
  * Séparateur `or continue with` suivi des deux boutons fédérés **`Continue with Google`** et **`Continue with GitHub`** intégrés dans la charte graphique existante.

---

### Capture 2 : Écran de Consentement Google OIDC (`cloud inpt`)

![Écran de consentement Google OAuth2](<screenshots/sprint6/google auth.png>)

* **Fichier :** [`screenshots/sprint6/google auth.png`](<screenshots/sprint6/google auth.png>)
* **Flux :** Redirection depuis `/api/auth/oauth2/authorization/google` vers Google Identity (`accounts.google.com`) demandant l'accès au profil et à l'adresse e-mail vérifiée pour l'application **`cloud inpt`**.

---

### Capture 3 : Tableau de Bord Authentifié via Google Sign-In

![Dashboard authentifié via Google](<screenshots/sprint6/auth successfully by google.png>)

* **Fichier :** [`screenshots/sprint6/auth successfully by google.png`](<screenshots/sprint6/auth successfully by google.png>)
* **Interface :** `https://localhost/dashboard`
* **Éléments Clés Vérifiés :**
  * Bannière de succès : `Signed in successfully with your external provider.`
  * Session active créée automatiquement (`Welcome, yeaho2964@gmail.com`, statut **`ACTIVE`**).
  * Carte **`Connected Sign-In Providers`** affichant **`Google : Linked`** et le bouton **`Link GitHub`** prêt pour une liaison explicite.

---

### Capture 4 : Écran d'Autorisation GitHub OAuth2 (`cloud inpt`)

![Écran d'autorisation GitHub OAuth2](<screenshots/sprint6/github auth.png>)

* **Fichier :** [`screenshots/sprint6/github auth.png`](<screenshots/sprint6/github auth.png>)
* **Flux :** Redirection depuis `/api/auth/oauth2/authorization/github` vers GitHub (`github.com/login/oauth/authorize`) pour l'application **`cloud inpt`** (scopes `read:user`, `user:email`, callback `https://localhost`).

---

### Capture 5 : Tableau de Bord Authentifié via GitHub Sign-In

![Dashboard authentifié via GitHub](<screenshots/sprint6/github auth successfully.png>)

* **Fichier :** [`screenshots/sprint6/github auth successfully.png`](<screenshots/sprint6/github auth successfully.png>)
* **Interface :** `https://localhost/dashboard`
* **Éléments Clés Vérifiés :**
  * Bannière de succès : `Signed in successfully with your external provider.`
  * Session active créée pour l'adresse e-mail principale vérifiée GitHub (`Welcome, aslouneyahya@gmail.com`, statut **`ACTIVE`**).
  * Carte **`Connected Sign-In Providers`** affichant **`GitHub : Linked`** et **`Google : Link Google`**.

---

## 🛠️ Problèmes Rencontrés & Résolutions Apportées

| Problème Rencontré | Cause Racine Identifiée | Solution Appliquée |
| :--- | :--- | :--- |
| **Routes `/oauth2/**` bloquées hors du proxy `/api`** | Nginx (`nginx.conf`) et Vite (`vite.config.js`) ne routent que `/api/` vers Spring Boot | Configuration des URI d'autorisation et de callback sous `/api/auth/oauth2/authorization/*` et `/api/auth/login/oauth2/code/*` dans `SecurityConfig.java` et `OAuth2ClientConfiguration.java`. |
| **Session OAuth ignorée par `/api/auth/me` et `/api/vms`** | L'application lit l'attribut de session `USER_ID` (UUID) plutôt que le seul `Authentication` Spring Security | Création de `OAuth2AuthenticationSuccessHandler` qui persiste l'utilisateur et écrit `AuthService.SESSION_USER_ID_KEY` (`USER_ID`) dans la session Redis. |
| **Cookie de session perdu au retour du redirect externe** | Un cookie `SameSite=Strict` n'est pas transmis lors du retour cross-site en `GET` depuis Google/GitHub | Configuration explicite `server.servlet.session.cookie.same-site: lax` dans `application.yml`. |
| **Crash au démarrage du conteneur (`BeanCreationException`)** | `GitHubOAuth2UserService` possédait deux constructeurs (production + test unitaire) sans `@Autowired` | Ajout de `@Autowired` sur le constructeur `RestClient.Builder` de `GitHubOAuth2UserService.java`. |
| **Erreur HTTP 500 quand les secrets OAuth sont absents** | `OAuth2AuthorizationRequestRedirectFilter` lève une exception si un `registrationId` n'est pas enregistré | Ajout de `OAuth2ProviderAvailabilityFilter` avant le filtre OAuth2 pour rediriger vers `/login?oauth=unavailable`. |
| **Risque de prise de contrôle de compte (*Account Takeover*)** | Associer automatiquement un compte OAuth à un compte local uniquement via l'email permettrait un détournement si l'email n'était pas contrôlé | Politique stricte dans `OAuthAccountService` : création uniquement si email inédit ; si email déjà connu, refus + invitation à se connecter localement puis utiliser `POST /api/auth/link/{provider}`. |

---

## 🔬 Commandes de Vérification

```bash
# 1. Exécuter les 27 tests unitaires & d'intégration Backend (dans Docker)
docker run --rm -v "${PWD}/backend:/app" -v inpt_m2:/root/.m2 -w /app maven:3.9-eclipse-temurin-21 mvn test

# 2. Construire le bundle production Frontend
docker exec projetdinnovation-frontend-1 npm run build

# 3. Vérifier l'état des fournisseurs OAuth en direct
curl -k -s https://localhost/api/auth/oauth/status
```
