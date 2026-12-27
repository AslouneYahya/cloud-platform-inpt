# Rapport Technique Complet — INPT Cloud Platform (IaaS & Auth Service)

> **Projet d'Innovation — Institut National des Postes et Télécommunications (INPT, Rabat)**  
> **Étudiant :** Yahya ASLOUNE  
> **Encadrantes :** Pr. Safae DAHMANI & Pr. Kaouthar BOUSSELAM  
> **Dépôt GitHub :** [AslouneYahya/cloud-platform-inpt](https://github.com/AslouneYahya/cloud-platform-inpt)  
> **Période du projet :** 14 octobre 2026 (`1ccab6e`) → 27 décembre 2026 (`0732a78`) — **67+ commits**, **6 Sprints livrés**

---

## Table des Matières
1. [Résumé Exécutif](#1-résumé-exécutif)
2. [Contexte, Problématique & Contraintes Réelles](#2-contexte-problématique--contraintes-réelles)
3. [Architecture Technique Globale](#3-architecture-technique-globale)
4. [Déroulement Détaillé Sprint par Sprint (Sprints 1 à 6)](#4-déroulement-détaillé-sprint-par-sprint-sprints-1-à-6)
5. [Modèle de Données & Catalogue Complet des APIs](#5-modèle-de-données--catalogue-complet-des-apis)
6. [Cartographie Complète du Code Source](#6-cartographie-complète-du-code-source)
7. [Journal des Problèmes Rencontrés & Solutions d'Ingénierie](#7-journal-des-problèmes-rencontrés--solutions-dingénierie)
8. [Matrice de Validation, Tests Automatisés & Preuves Visuelles](#8-matrice-de-validation-tests-automatisés--preuves-visuelles)
9. [Perspectives d'Évolution (Sprint 7)](#9-perspectives-dévolution-sprint-7)

---

## 1. Résumé Exécutif

**INPT Cloud Platform** est une plateforme **IaaS (Infrastructure-as-a-Service)** complète conçue de bout en bout, associant un **Control Plane Web sécurisé** (conteneurisé via Docker Compose) et un **Cluster d'Hyperviseurs Bare-Metal** exécuté sur **3 Raspberry Pi 4 ARM64 physiques**.

Au fil de **6 Sprints** itératifs, la plateforme a évolué d'un service d'authentification sécurisé vers une infrastructure cloud décentralisée et résiliente :
* **Sécurité & Identité Hybride :** conformité aux recommandations **NIST SP 800-63B** et **OWASP ASVS** (hachage **Argon2id**, limitation de débit **Bucket4j**, résistance aux attaques temporelles, sessions distribuées **Redis 7**, identifiants **UUIDv7**), enrichie en Sprint 6 par la connexion fédérée **OAuth 2.0 / OIDC (Google & GitHub)** avec politique stricte anti-prise de contrôle de compte (*Account Takeover*).
* **Virtualisation Matérielle Native ARM64 :** provisionnement réel de machines virtuelles via **QEMU/KVM (`/dev/kvm`, `-enable-kvm -cpu host`)**, disques différentiels **QCOW2 Copy-on-Write (`< 0.2s`)** et injection **Cloud-Init (`cloud-localds`)**.
* **Cluster 100 % Décentralisé Pair-à-Pair (`cluster-node`) :** suppression de tout point unique de défaillance (*SPOF*) grâce à un démon **`PEER`** homogène sur chaque Raspberry Pi, des répliques **Cloudflare Tunnel**, un protocole de synchronisation **Gossip** (`merge_peers`), un **Garbage Collector TTL 180s** (`purge_stale_peers`) et une file de tâches élastique avec **Watchdog**.

---

## 2. Contexte, Problématique & Contraintes Réelles

Le projet devait répondre simultanément à des exigences **académiques, de sécurité et de terrain** :

1. **Isolation Wi-Fi du campus INPT (*AP Client Isolation*) :**  
   Sur le réseau Wi-Fi universitaire, les communications directes IP-à-IP entre appareils du même sous-réseau (`192.168.x.y → 192.168.x.z`) sont bloquées par les bornes d'accès. Toute architecture reposant sur des appels LAN directs entre Master et Workers échoue sur le campus.
2. **Absence d'IP publique & interdiction d'ouvrir des ports entrants :**  
   Les Raspberry Pi fonctionnent derrière des NAT/pare-feux sans redirection de ports. L'exposition sécurisée vers l'extérieur devait s'appuyer exclusivement sur des **tunnels sortants chiffrés**.
3. **Ressources matérielles contraintes (Raspberry Pi 4 — 4 Go RAM, carte SD, ARM64) :**  
   L'émulation logicielle pure étant trop lente et la capacité disque limitée, il fallait exploiter l'accélération matérielle **KVM ARM64**, les disques différentiels **QCOW2**, des vérifications mémoire pré-vol (`free -m`) anti-OOM et un démon Edge très léger (~30 Mo RAM).
4. **Élimination du SPOF (*Single Point of Failure*) :**  
   Dans une architecture classique *Master/Worker*, la coupure du Master rend l'API et le cluster inopérants. L'architecture finale devait rester **100 % accessible sur son domaine public** même en cas de panne physique d'un nœud.
5. **Compatibilité stricte de l'authentification :**  
   L'ajout de Google et GitHub OAuth2 en Sprint 6 devait préserver intégralement les contrats REST existants (`/api/auth/register`, `/login`, `/logout`, `/me`) et ne jamais fusionner silencieusement un compte externe avec un compte local sur simple correspondance d'email.

---

## 3. Architecture Technique Globale

### 3.1. Vue d'Ensemble (Control Plane + Edge Cluster P2P)

```mermaid
flowchart LR
    U["Utilisateur / Jury (Navigateur)"] -->|"HTTPS :443 (TLS 1.2/1.3, HSTS, CSP)"| N["Nginx Reverse Proxy (Alpine)"]
    N -->|"/"| F["Frontend React 18 + Vite"]
    N -->|"/api/**"| B["Backend Spring Boot 3.3.2 (Java 21)"]
    B <-->|"JPA / Hibernate (UUIDv7)"| PG[("PostgreSQL 16")]
    B <-->|"Spring Session (USER_ID)"| RD[("Redis 7")]
    B <-->|"OAuth2 Authorization Code + OIDC"| IDP["Google Identity & GitHub OAuth"]

    B -->|"HTTPS + X-Cluster-Token"| CF["Cloudflare Zero Trust Edge (master.aslouneyahya.com)"]
    U -->|"Dashboard P2P Public"| CF

    CF <-->|"cloudflared Replica + Gossip"| P1["node-pi-01 (PEER :5000 + KVM)"]
    CF <-->|"cloudflared Replica + Gossip"| P2["node-pi-02 (PEER :5000 + KVM)"]
    CF <-->|"cloudflared Replica + Gossip"| P3["node-pi-03 (PEER :5000 + KVM)"]
```

### 3.2. Découpage en Deux Plans Complémentaires

| Plan | Environnement | Composants | Responsabilités |
| :--- | :--- | :--- | :--- |
| **Control Plane Web** | Docker Compose (`nginx`, `backend`, `frontend`, `db`, `redis`) | Nginx Alpine, Spring Boot 3.3.2, React 18, PostgreSQL 16, Redis 7 | Terminaison TLS, authentification Argon2id & OAuth2/OIDC, rate-limiting, multi-tenancy, quotas VMs, historique `VmLog`, UI d'administration et console Web SSH. |
| **Edge Hypervisor Plane** | Bare-Metal Raspberry Pi OS 64-bit (`systemd`) | `cluster-node` (FastAPI + Uvicorn), Bash, QEMU/KVM, `cloud-localds`, `cloudflared` | Sondes physiques (`/sys`, `free`, `df`), virtualisation `/dev/kvm`, disques QCOW2 CoW, maillage P2P (Gossip + TTL Reaper 180s), file partagée + Watchdog, dashboard Edge. |

---

## 4. Déroulement Détaillé Sprint par Sprint (Sprints 1 à 6)

### Sprint 1 — Socle d'Authentification Sécurisée & Infrastructure Docker
* **Objectif :** poser une base d'authentification conforme **NIST SP 800-63B** et **OWASP ASVS** dans une pile Docker reproductible.
* **Implémentation clé :**
  * **Entité [`User.java`](backend/src/main/java/ma/inpt/cloud/user/User.java) :** clé primaire **UUIDv7** générée en `@PrePersist` via `UuidCreator.getTimeOrderedEpoch()` (évitant l'énumération d'identifiants et optimisant les index B-Tree PostgreSQL), `email` unique insensible à la casse, `passwordHash`, `AccountStatus` (`ACTIVE`, `PENDING_VERIFICATION`, etc.), `failedLoginAttempts`, `lockoutUntil`.
  * **Hachage Argon2id ([`SecurityConfig.java`](backend/src/main/java/ma/inpt/cloud/config/SecurityConfig.java)) :** `new Argon2PasswordEncoder(16, 32, 1, 65_536, 3)` (sel 16 octets, hash 32 octets, parallélisme 1, mémoire 64 MiB, 3 itérations).
  * **Résistance aux attaques temporelles ([`AuthService.java`](backend/src/main/java/ma/inpt/cloud/auth/service/AuthService.java)) :** si l'email est inconnu lors du `login()`, un hachage factice (`passwordEncoder.encode("dummy-password-to-prevent-timing-attack")`) est exécuté afin d'égaliser le temps de réponse.
  * **Anti-Force-Brute ([`RateLimitService.java`](backend/src/main/java/ma/inpt/cloud/auth/service/RateLimitService.java)) :** algorithme *Token Bucket* via **Bucket4j 8.10.1** (5 jetons max, recharge gloutonne de 5 jetons/minute par clé `<ip>:<email>`).
  * **Sessions distribuées Redis 7 :** `AuthService` lie l'attribut `USER_ID` à la session HTTP persistée dans Redis (`spring.session.store-type: redis`, namespace `auth:session`, expiration `30m`), avec `sessionFixation().migrateSession()`.
  * **Reverse Proxy [`nginx.conf`](nginx/nginx.conf) :** redirection HTTP `80 → 443`, TLS 1.2/1.3, `Strict-Transport-Security` (`63072000s`, `includeSubDomains; preload`), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy` et CSP.
  * **Données de démo ([`SeedRunner.java`](backend/src/main/java/ma/inpt/cloud/util/SeedRunner.java)) :** profil `seed` idempotent créant `admin@inpt.ma` (`Admin1234!`) et `demo@inpt.ma` (`Demo1234!`).

---

### Sprint 2 — Orchestration Edge & Nœud Maître Physique (Raspberry Pi 4)
* **Objectif :** relier le Control Plane Cloud au premier Raspberry Pi 4 physique sans exposer de ports entrants.
* **Implémentation clé :**
  * **Cloudflare Tunnel Zero Trust :** démon `cloudflared` ARM64 exposant le listener FastAPI local (`:5000`) sur `https://master.aslouneyahya.com` via connexion sortante chiffrée.
  * **Cycle de vie VM dans [`VmService.java`](backend/src/main/java/ma/inpt/cloud/vm/service/VmService.java) :**
    * Quota utilisateur strict (`MAX_VMS_PER_USER = 5` hors VMs `TERMINATED`).
    * Validation OS (`Ubuntu 22.04 LTS`, `Debian 12 Bookworm`, `Alpine Linux 3.19`) et présence obligatoire d'une clé publique SSH ou d'un mot de passe initial.
    * Persistance initiale en PostgreSQL (`virtual_machines`, entité [`Vm.java`](backend/src/main/java/ma/inpt/cloud/vm/Vm.java)) puis appel HTTP authentifié (`X-Cluster-Token` / API Key) vers le nœud Raspberry Pi.
  * **Contrôle pré-vol & Rollback Anti-OOM :** vérification de la RAM disponible réelle (`free -m | awk '/^Mem:/{print $7}'`) avant création ; en cas de dépassement ou d'échec, nettoyage immédiat et passage en statut `FAILED` avec journalisation de l'erreur.

---

### Sprint 3 — Télémétrie Temps Réel, Streaming de Logs AWS-Style & Web SSH
* **Objectif :** offrir une observabilité complète du matériel et des instances déployées.
* **Implémentation clé :**
  * **Sondes matérielles ([`check_health.sh`](cluster-node/scripts/check_health.sh)) :** lecture directe du modèle (`/proc/device-tree/model`), température SoC (`/sys/class/thermal/thermal_zone0/temp`), charge CPU (`/proc/loadavg`), cœurs (`nproc`), RAM (`free -m`) et disque (`df -m /`).
  * **Journalisation structurée ([`VmLog.java`](backend/src/main/java/ma/inpt/cloud/vm/VmLog.java), [`VmLiveLogsModal.jsx`](frontend/src/components/VmLiveLogsModal.jsx)) :** suivi étape par étape (`VALIDATION`, `RESOURCE_ALLOCATION`, `STORAGE_INIT`, `CLOUD_INIT`, `NETWORK_SETUP`, `BOOT_COMPLETE`) avec sévérité, auto-scroll, filtrage et export `.log`.
  * **Console Web SSH ([`VmTerminalModal.jsx`](frontend/src/components/VmTerminalModal.jsx), [`exec.sh`](cluster-node/scripts/exec.sh)) :** exécution isolée dans le contexte invité de la VM (SSH vers l'IP de la VM, socket série `console.sock` via `socat`, ou contexte PID QEMU), avec interdiction de fuite shell vers l'hôte.
  * **Dashboard Matériel Public (`https://master.aslouneyahya.com/dashboard`) :** interface sombre temps réel exposant télémétrie hôte et consommation par VM.

---

### Sprint 4 — Cluster Multi-Nœuds (Master / Worker) & Virtualisation Matérielle KVM
* **Objectif :** passer d'un nœud unique à un cluster distribué *Master + Worker(s)* avec accélération matérielle KVM.
* **Innovations majeures ([`SPRINT4_README.md`](SPRINT4_README.md)) :**
  * **Contournement de l'AP Client Isolation (*Outbound Tunnel Task Queue*) :** les Workers interrogent le Master via Cloudflare (`POST /api/nodes/{node_id}/poll` toutes les `1.5s`), exécutent les ordres localement et acquittent via `POST /api/nodes/tasks/{task_id}/complete`.
  * **Least-Loaded Scheduler :** sélection automatique du nœud en ligne ayant le plus faible taux d'occupation RAM (avec possibilité de ciblage explicite `target_node_id`).
  * **Virtualisation KVM ARM64 ([`provision_kvm.sh`](cluster-node/scripts/provision_kvm.sh)) :**
    * Détection `/dev/kvm` → `-enable-kvm -cpu host` sur `qemu-system-aarch64 -M virt`.
    * Création de disques différentiels QCOW2 (`qemu-img create -f qcow2 -b "$BASE_IMG" -F qcow2 "$DISK_IMG"`) en `< 0.2s`.
    * Génération d'un ISO `seed.iso` via `cloud-localds` pour injecter clé SSH, mot de passe et hostname.
    * Attribution IP isolée `10.244.<subnet>.<vm>` et stockage des métadonnées dans `/var/lib/inpt-cloud/vms/<VM_ID>/vm.conf`.

---

### Sprint 5 — Décentralisation 100 % Peer-to-Peer (`cluster-node`) & Haute Disponibilité
* **Objectif :** éliminer totalement le SPOF du Master Node et unifier la flotte des **3 Raspberry Pi 4**.
* **Progression en 3 paliers :**
  1. **US5.1 — Scale-Out Multi-Workers (`d0ff3d1`) :** agrégation dynamique de flotte (12 cœurs ARM Cortex-A72, 11 382 Mo RAM pool), simulateur [`simulate_multi_workers.py`](worker-node/simulate_multi_workers.py).
  2. **US5.2 — Pool Élastique & Haute Disponibilité (`39771ef`) :** file de tâches partagée (`shared_tasks`), **Watchdog** récupérant les tâches bloquées (`> 18s`) ou assignées à un nœud hors-ligne (`> 25s`), et prototype d'élection Multi-Master ([`docs/MULTI_MASTER_HA.md`](docs/MULTI_MASTER_HA.md), [`master-node/app/ha.py`](master-node/app/ha.py), [`worker-node/ha.py`](worker-node/ha.py)).
  3. **US5.3 & US5.4 — Démon Universel P2P [`cluster-node/`](cluster-node/app/main.py) :**
     * Tous les Raspberry Pi exécutent exactement le même code et le même rôle **`PEER`** sur le port `5000`, déployé en 1 commande via [`install_node.sh`](cluster-node/install_node.sh) (qui installe aussi une réplique `cloudflared.service` par nœud).
     * **Synchronisation Gossip (`8b73d60`) :** chaque heartbeat vers `https://master.aslouneyahya.com/api/nodes/heartbeat` renvoie la table `peers` et déclenche `peer_mesh.merge_peers()` afin de faire converger toutes les répliques Cloudflare.
     * **Garbage Collector TTL (`b32e9c1`) :** `purge_stale_peers(180.0)` évince les nœuds muets depuis plus de 3 minutes et empêche `merge_peers()` de les ressusciter.
     * **Observabilité & Chaos Testing ([`SPRINT5_README.md`](SPRINT5_README.md)) :** badge **`📍 HÔTE ACTIF` / `PEER (HÔTE)`** mettant en évidence le Raspberry Pi qui répond à la requête ; arrêt physique de `node-pi-01` validé avec bascule transparente et zéro interruption vers `node-pi-03` (`2/3` nœuds actifs).

---

### Sprint 6 — Authentification Fédérée OAuth2 / OIDC (Google & GitHub) & Liaison Explicite
* **Objectif :** moderniser la connexion avec Google et GitHub tout en maintenant à 100 % la connexion locale Argon2id et les contrats API existants.
* **Implémentation clé ([`SPRINT6_README.md`](SPRINT6_README.md)) :**
  * **Configuration externalisée tolérante ([`OAuth2ClientConfiguration.java`](backend/src/main/java/ma/inpt/cloud/config/OAuth2ClientConfiguration.java), [`ConfigurableClientRegistrationRepository.java`](backend/src/main/java/ma/inpt/cloud/config/ConfigurableClientRegistrationRepository.java)) :** les fournisseurs ne sont enregistrés que si `GOOGLE_CLIENT_ID`/`SECRET` ou `GITHUB_CLIENT_ID`/`SECRET` sont définis (via `.env` ignoré par Git). Sans secrets, le serveur démarre et l'authentification par mot de passe reste pleinement opérationnelle.
  * **Identités externes ([`OAuthIdentity.java`](backend/src/main/java/ma/inpt/cloud/user/OAuthIdentity.java)) :** table `oauth_identities` avec UUIDv7 et double contrainte d'unicité `(provider, provider_subject)` et `(user_id, provider)`.
  * **Vérification stricte d'email GitHub ([`GitHubOAuth2UserService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserService.java)) :** appel à `https://api.github.com/user/emails` avec `Authorization: Bearer` et `User-Agent: INPT-Cloud-Platform` pour n'accepter que l'email `primary=true && verified=true`.
  * **Politique Anti-Account Takeover ([`OAuthAccountService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthAccountService.java)) :**
    1. Sujet déjà lié → connexion directe si le compte est `ACTIVE`.
    2. Premier sign-in avec email inédit → création d'un compte `ACTIVE` (mot de passe aléatoire inutilisable encodé Argon2id) + `OAuthIdentity`.
    3. Email déjà présent sur un compte local non lié → **refus de connexion et de liaison automatique** (`OAuthAccountLinkRequiredException` → `/login?oauth=link-required`).
    4. Liaison explicite → l'utilisateur doit d'abord se connecter localement, puis appeler `POST /api/auth/link/{provider}` ([`OAuthLinkController.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthLinkController.java)) avant d'autoriser le fournisseur.
  * **Pont de session & Protection disponibilité :** [`OAuth2AuthenticationSuccessHandler.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandler.java) écrit `USER_ID` en session Redis (`SameSite=Lax` dans [`application.yml`](backend/src/main/resources/application.yml)) ; [`OAuth2ProviderAvailabilityFilter.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2ProviderAvailabilityFilter.java) intercepte les fournisseurs absents avant redirection.
  * **Frontend accessible ([`LoginPage.jsx`](frontend/src/pages/LoginPage.jsx), [`DashboardPage.jsx`](frontend/src/pages/DashboardPage.jsx)) :** boutons `Continue with Google` et `Continue with GitHub`, gestion des paramètres `?oauth=link-required|unavailable|failed|success|linked|link-failed`, carte `Connected Sign-In Providers` avec boutons `Link Google` / `Link GitHub`.

---

## 5. Modèle de Données & Catalogue Complet des APIs

### 5.1. Schéma Relationnel PostgreSQL 16 (`authdb`)

| Table | Clé Primaire | Colonnes & Contraintes Principales | Rôle |
| :--- | :--- | :--- | :--- |
| **`users`** | `id` (UUIDv7) | `email` (UNIQUE, `254`), `password_hash` (Argon2id), `status` (`AccountStatus`), `failed_login_attempts`, `lockout_until`, `created_at`, `updated_at` | Comptes utilisateurs locaux et OAuth |
| **`oauth_identities`** | `id` (UUIDv7) | `provider` (`google`/`github`), `provider_subject`, `user_id` (FK → `users.id`), `created_at`, UNIQUE `(provider, provider_subject)`, UNIQUE `(user_id, provider)` | Liaison stable aux fournisseurs OAuth2 |
| **`virtual_machines`** | `id` (UUIDv7) | `name`, `owner_id`, `os`, `cpu`, `ram_mb`, `disk_gb`, `status` (`VmStatus`), `ip_address`, `ssh_public_key`, `initial_password`, `firewall_rules`, `node_id`, `error_message` | Inventaire multi-tenant des VMs |
| **`vm_logs`** | `id` (UUIDv7) | `vm_id`, `stage`, `level`, `message`, `timestamp` | Journaux de déploiement CloudWatch-style |

### 5.2. Endpoints Control Plane (`Spring Boot :8080` via `/api`)

| Domaine | Méthode & Route | Accès | Rôle |
| :--- | :--- | :--- | :--- |
| **Auth Locale** | `POST /api/auth/register` | Public | Création de compte (`201` / `409` / `400`) |
| **Auth Locale** | `POST /api/auth/login` | Public | Authentification Argon2id + Bucket4j (`200` / `401` / `403` / `429`) |
| **Auth Locale** | `POST /api/auth/logout` | Session | Invalidation de session Redis (`200`) |
| **Auth Locale** | `GET /api/auth/me` | Session | Profil (`email`, `status`) via `USER_ID` (`200` / `401` / `404`) |
| **OAuth2** | `GET /api/auth/oauth/status` | Public / Session | Booléens `providers` (`google`, `github`) + `linkedProviders` si connecté |
| **OAuth2** | `GET /api/auth/oauth2/authorization/{provider}` | Public | Redirection OAuth2 (ou `/login?oauth=unavailable` si non configuré) |
| **OAuth2** | `GET /api/auth/login/oauth2/code/{provider}` | Public | Callback OAuth2/OIDC écrivant `USER_ID` en session Redis |
| **OAuth2** | `POST /api/auth/link/{provider}` | Session | Pose l'intention de liaison explicite et retourne `authorizationUrl` |
| **VMs** | `POST /api/vms`, `GET /api/vms`, `GET /api/vms/{id}` | Session | Provisionnement et consultation multi-tenant |
| **VMs** | `POST /api/vms/{id}/start\|stop\|restart`, `DELETE /api/vms/{id}` | Session | Cycle de vie KVM |
| **VMs** | `GET /api/vms/{id}/logs`, `POST /api/vms/{id}/exec` | Session | Streaming des logs et console Web SSH |

### 5.3. Endpoints Cluster P2P (`cluster-node :5000` via Cloudflare)

| Méthode & Route | Protection | Rôle |
| :--- | :--- | :--- |
| `GET /health` | Public | Télémétrie matérielle du nœud répondant |
| `GET /`, `GET /dashboard` | Public | Dashboard Web P2P consolidé avec mise en évidence `HÔTE ACTIF` |
| `GET /api/cluster/nodes`, `/api/cluster/capacity`, `/api/cluster/vms` | Public | Topologie, capacité cumulée et VMs agrégées du cluster |
| `POST /vms`, `POST /vms/{id}/action`, `DELETE /vms/{id}`, `POST /vms/{id}/exec` | Local / Cluster | Exécution locale ou routage vers le pair hébergeant |
| `POST /api/nodes/register`, `POST /api/nodes/heartbeat` | `X-Cluster-Token` | Enrôlement, télémétrie 5s et synchronisation Gossip |
| `POST /api/nodes/{node_id}/poll`, `POST /api/nodes/tasks/{task_id}/complete` | `X-Cluster-Token` | File de tâches distribuée avec Watchdog |

---

## 6. Cartographie Complète du Code Source

| Dossier | Fichiers Clés | Rôle |
| :--- | :--- | :--- |
| **`nginx/`** | `nginx.conf` | Reverse proxy TLS 1.2/1.3, headers sécurité, routage `/api/` et WebSocket Vite |
| **`backend/.../auth/`** | `AuthController.java`, `AuthService.java`, `RateLimitService.java`, `dto/*` | Authentification locale Argon2id, Bucket4j, session `USER_ID` |
| **`backend/.../auth/oauth/`** | `OAuthAccountService.java`, `GitHubOAuth2UserService.java`, `OAuthLinkController.java`, `OAuth2ProviderAvailabilityFilter.java`, `OAuth2AuthenticationSuccessHandler.java`, `OAuth2AuthenticationFailureHandler.java`, `OAuthSessionAttributes.java` | Flux Google/GitHub OAuth2, validation emails, liaison explicite et pont Redis |
| **`backend/.../config/`** | `SecurityConfig.java`, `OAuth2ClientConfiguration.java`, `ConfigurableClientRegistrationRepository.java` | Chaîne Spring Security 6, CORS, headers et enregistrement conditionnel OAuth2 |
| **`backend/.../user/`** | `User.java`, `UserRepository.java`, `AccountStatus.java`, `OAuthIdentity.java`, `OAuthIdentityRepository.java` | Modèle utilisateurs & identités externes (UUIDv7) |
| **`backend/.../vm/`** | `VmController.java`, `VmService.java`, `Vm.java`, `VmLog.java`, `VmRepository.java`, `VmLogRepository.java` | Orchestration métier des VMs, quotas, logs et Web SSH |
| **`frontend/src/`** | `App.jsx`, `api/auth.js`, `api/vms.js`, `pages/LoginPage.jsx`, `pages/DashboardPage.jsx`, `components/VmManager.jsx`, `components/VmLiveLogsModal.jsx`, `components/VmTerminalModal.jsx` | Portail React 18 (login hybride, liaison providers, gestion VMs, logs, terminal) |
| **`cluster-node/`** | `app/main.py`, `app/mesh.py`, `app/dashboard.py`, `app/image_manager.py`, `app/schemas.py`, `app/config.py`, `install_node.sh`, `scripts/*.sh` | Démon universel P2P, Gossip, GC TTL 180s, KVM/QCOW2/Cloud-Init, `cloudflared` |
| **`tests/` & `backend/src/test/`** | 4 fichiers Python (`test_*.py`) + 8 fichiers JUnit 5 (`*Test.java`) | 46 tests automatisés (19 Python + 27 Java) |

---

## 7. Journal des Problèmes Rencontrés & Solutions d'Ingénierie

| # | Problème | Cause Racine | Solution Retenue |
| :-: | :--- | :--- | :--- |
| 1 | **AP Isolation Wi-Fi INPT** | Blocage des paquets inter-clients sur le LAN universitaire | Communications sortantes HTTPS via Cloudflare Tunnel (*Long-Polling* + Gossip) |
| 2 | **Erreurs APT 404 & blocages IPv6** | Dépôts Debian Bullseye obsolètes et IPv6 défaillant sur le Wi-Fi | `Acquire::ForceIPv4 "true"`, désactivation `security.debian.org`, purge `/var/lib/apt/lists/*` |
| 3 | **HTTP 502 lors de l'arrêt partiel d'un Pi** | Stopper `inpt-node` en laissant `cloudflared` actif routait vers un port 5000 fermé | Arrêt conjoint de `inpt-node` et `cloudflared` lors des crash-tests → bascule Edge instantanée |
| 4 | **Split-Brain entre répliques Cloudflare** | Round-Robin Cloudflare envoyait les heartbeats sur des Pis distincts sans partage | Protocole **Gossip** (`merge_peers`) fusionnant les tables de pairs à chaque heartbeat |
| 5 | **Nœud fantôme `worker-pi-02` sur l'UI** | Ancien daemon Worker Sprint 4 resté actif sur le Pi 3 + masquage UI `.replace()` | Suppression du démon sur Pi 3, affichage brut `node_id` et **GC TTL 180s** (`purge_stale_peers`) |
| 6 | **Routes OAuth hors du proxy `/api`** | Nginx et Vite ne transmettent que `/api/` au backend | URI OAuth2 configurées sous `/api/auth/oauth2/**` et `/api/auth/login/oauth2/code/*` |
| 7 | **Session OAuth non reconnue par `/me`** | `/api/auth/me` lit l'attribut `USER_ID` et `SameSite=Strict` bloque le retour cross-site | `OAuth2AuthenticationSuccessHandler` écrit `USER_ID` + `same-site: lax` dans `application.yml` |
| 8 | **`BeanCreationException` & HTTP 500 OAuth** | Double constructeur sans `@Autowired` dans `GitHubOAuth2UserService` + absence de secrets | `@Autowired` ajouté + `OAuth2ProviderAvailabilityFilter` redirigeant vers `/login?oauth=unavailable` |

---

## 8. Matrice de Validation, Tests Automatisés & Preuves Visuelles

### 8.1. Tests Automatisés (46 / 46 Réussis)
* **Backend Spring Boot & OAuth2 (27 / 27 — `mvn test` dans `maven:3.9-eclipse-temurin-21`) :**
  * [`AuthControllerRegressionTest`](backend/src/test/java/ma/inpt/cloud/auth/AuthControllerRegressionTest.java) (3 tests) : non-régression `/register`, `/login`, `/logout`, `/me`.
  * [`OAuthFlowWebMvcTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuthFlowWebMvcTest.java) (4 tests) : redirections Google/GitHub, non-fuite des secrets, liaison authentifiée.
  * [`UnconfiguredOAuthWebMvcTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/UnconfiguredOAuthWebMvcTest.java) (1 test) : repli sûr sans secrets OAuth.
  * [`OAuthAccountServiceTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuthAccountServiceTest.java) (5 tests) : création 1er login, refus liaison silencieuse, résolution stable, conflits.
  * [`GitHubOAuth2UserServiceTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserServiceTest.java) (3 tests) : sélection email `primary+verified`, rejet email non vérifié, erreurs API.
  * [`OAuth2AuthenticationSuccessHandlerTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandlerTest.java) (7 tests) & [`OAuth2AuthenticationFailureHandlerTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationFailureHandlerTest.java) (2 tests).
  * [`OAuth2ClientConfigurationTest`](backend/src/test/java/ma/inpt/cloud/config/OAuth2ClientConfigurationTest.java) (2 tests).
* **Cluster P2P, Pool Décentralisé & HA (19 / 19 — `python -m unittest discover -s tests -p "test_*.py"`) :**
  * [`test_us51_multi_worker_scaleout.py`](tests/test_us51_multi_worker_scaleout.py) (3 tests), [`test_us52_decentralized_pool.py`](tests/test_us52_decentralized_pool.py) (5 tests), [`test_ha_leader_election.py`](tests/test_ha_leader_election.py) (5 tests), [`test_unified_peer_node.py`](tests/test_unified_peer_node.py) (6 tests dont Gossip et TTL Reaper).
* **Frontend Production Build (`npm run build`) :** `95 modules transformed` en `1.95s`.

### 8.2. Galeries de Captures d'Écran Vérifiées
* **Sprints 1–3 (Login, VMs, Docker, Cloudflare, Logs, Web SSH) :** [`README.md`](README.md) (`screenshots/*.png|jpeg`).
* **Sprint 4 (Cluster KVM Master/Worker — 8 captures) :** [`SPRINT4_README.md`](SPRINT4_README.md) / [`screenshots/sprint4/README.md`](screenshots/sprint4/README.md).
* **Sprint 5 (Cluster 100 % P2P & Chaos Failover — 2 captures) :** [`SPRINT5_README.md`](SPRINT5_README.md) / [`screenshots/sprint5/README.md`](screenshots/sprint5/README.md).
* **Sprint 6 (Google OIDC & GitHub OAuth2 End-to-End — 5 captures) :** [`SPRINT6_README.md`](SPRINT6_README.md) / [`screenshots/sprint6/README.md`](screenshots/sprint6/README.md).

---

## 9. Perspectives d'Évolution (Sprint 7)

Consignées dans [`BACKLOG.md`](BACKLOG.md) à titre d'améliorations continues :
1. Implémentation de `POST /api/nodes/{node_id}/delete` avec propagation de *tombstones* Gossip dans `cluster-node/app/main.py` pour le retrait manuel instantané d'un pair `OFFLINE` (en complément du GC automatique à 180s).
2. Détection de l'IP physique LAN réelle (`eth0`/`wlan0`) dans les heartbeats `cluster-node` au lieu de `127.0.0.1` à travers Cloudflare Tunnel.
3. Validation de bout en bout des appels `VmService` du Control Plane Docker vers le maillage P2P `cluster-node`.
