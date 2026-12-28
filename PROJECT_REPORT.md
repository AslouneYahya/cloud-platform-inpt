# Rapport Technique Complet — INPT Cloud Platform (IaaS & Auth Service)

> **Projet d'Innovation — Institut National des Postes et Télécommunications (INPT, Rabat)**  
> **Étudiant :** Yahya ASLOUNE  
> **Encadrantes :** Pr. Safae DAHMANI & Pr. Kaouthar BOUSSELAM  
> **Dépôt GitHub :** [AslouneYahya/cloud-platform-inpt](https://github.com/AslouneYahya/cloud-platform-inpt)  
> **Période du projet :** 14 octobre 2026 (`1ccab6e`) → 27 décembre 2026 (`66458e8`) — **68+ commits**, **6 Sprints livrés**

---

## Table des Matières
1. [Fiche Signalétique & Résumé Exécutif](#1-fiche-signalétique--résumé-exécutif)
2. [Contexte, Problématique & Contraintes de Terrain](#2-contexte-problématique--contraintes-de-terrain)
3. [Architecture Technique Globale](#3-architecture-technique-globale)
4. [Étude Détaillée Sprint par Sprint (Sprints 1 à 6)](#4-étude-détaillée-sprint-par-sprint-sprints-1-à-6)
5. [Modèle de Données & Persistance Hybride](#5-modèle-de-données--persistance-hybride)
6. [Catalogue Exhaustif des APIs & Protocoles](#6-catalogue-exhaustif-des-apis--protocoles)
7. [Cartographie Complète du Code Source](#7-cartographie-complète-du-code-source)
8. [Journal des Problèmes Rencontrés & Résolutions d'Ingénierie](#8-journal-des-problèmes-rencontrés--résolutions-dingénierie)
9. [Matrice de Validation, Tests Automatisés & Preuves Visuelles](#9-matrice-de-validation-tests-automatisés--preuves-visuelles)
10. [Spécifications Algorithmiques Internes (P2P, KVM & OAuth2)](#10-spécifications-algorithmiques-internes-p2p-kvm--oauth2)
11. [Annexe Opérationnelle : Runbook de Déploiement & Maintenance](#11-annexe-opérationnelle--runbook-de-déploiement--maintenance)
12. [Limites Connues & Perspectives d'Évolution (Sprint 7)](#12-limites-connues--perspectives-dévolution-sprint-7)

---

## 1. Fiche Signalétique & Résumé Exécutif

**INPT Cloud Platform** est une plateforme **IaaS (Infrastructure-as-a-Service)** complète conçue, développée et validée sur matériel réel (**3 Raspberry Pi 4 ARM64**). Elle associe un **Control Plane Web sécurisé** (conteneurisé via Docker Compose) et un **Cluster d'Hyperviseurs Bare-Metal** décentralisé exécutant de véritables machines virtuelles accélérées par matériel (**QEMU/KVM**).

| Dimension | Détail |
| :--- | :--- |
| **Control Plane** | Nginx (Alpine TLS 1.2/1.3) + Spring Boot 3.3.2 (Java 21) + Spring Security 6 + React 18 (Vite) + PostgreSQL 16 + Redis 7 |
| **Edge / Hyperviseur** | Python 3 + FastAPI + Uvicorn + Bash + Systemd + QEMU/KVM (`qemu-system-aarch64 -enable-kvm`) + QCOW2 + Cloud-Init |
| **Connectivité Zero Trust** | Cloudflare Tunnel (`cloudflared` ARM64 multi-répliques) sur `https://master.aslouneyahya.com` |
| **Authentification** | Hybride : Locale (**Argon2id + Bucket4j + Anti-énumération**) + Fédérée (**OAuth 2.0 / OIDC Google & GitHub**) + Sessions Redis 7 |
| **Tests Automatisés** | **46 / 46 tests validés** (**27** tests JUnit 5 / Spring MockMvc dans Docker + **19** tests unitaires Python cluster/HA) |

---

## 2. Contexte, Problématique & Contraintes de Terrain

Le projet devait résoudre simultanément cinq contraintes fortes d'ingénierie logicielle, réseau et systèmes :

1. **Isolation Wi-Fi du campus INPT (*AP Client Isolation*) :**  
   Sur le réseau Wi-Fi universitaire, les bornes d'accès bloquent les communications directes IP-à-IP entre machines du même sous-réseau local (`192.168.x.y → 192.168.x.z`). Toute communication directe entre nœuds sur le LAN échoue sur le campus.
2. **Zéro port entrant & traversée NAT :**  
   Les Raspberry Pi opèrent derrière des routeurs/pare-feux sans IP publique fixe ni redirection de ports. Toute exposition vers le Control Plane ou le jury devait passer par des **tunnels chiffrés sortants**.
3. **Matériel contraint (Raspberry Pi 4 — 4 Go RAM, ARM64, carte SD) :**  
   L'émulation logicielle pure est trop lente et le stockage sur carte SD limité. Il fallait exploiter l'accélération matérielle `/dev/kvm`, des disques différentiels **QCOW2 Copy-on-Write (`< 0.2s`)**, des vérifications RAM pré-vol (`free -m`) anti-OOM et un démon Python léger (~30 Mo RAM).
4. **Suppression du Point Unique de Défaillance (*SPOF*) :**  
   Dans un schéma *Master/Worker*, la perte du Master coupe l'orchestration et l'URL publique. Le cluster devait évoluer vers une topologie homogène **Pair-à-Pair (`cluster-node`)** résistant à l'extinction d'un Pi sans coupure de service.
5. **Sécurité d'authentification conforme NIST SP 800-63B & OWASP ASVS :**  
   Lors de l'ajout d'OAuth2 (Google & GitHub) en Sprint 6, il était impératif de préserver les contrats existants (`/api/auth/register`, `/login`, `/logout`, `/me`) et d'interdire toute liaison silencieuse par simple correspondance d'email (protection contre la prise de contrôle de compte / *Account Takeover*).

---

## 3. Architecture Technique Globale

### 3.1. Topologie Générale (Control Plane Docker + Edge Cluster P2P)

```mermaid
flowchart LR
    U["Navigateur / Jury"] -->|"HTTPS :443 (TLS 1.2/1.3, HSTS, CSP)"| N["Nginx Reverse Proxy (Alpine)"]
    N -->|"/"| F["Frontend React 18 + Vite (:5173)"]
    N -->|"/api/**"| B["Backend Spring Boot 3.3.2 (:8080)"]
    B <-->|"JPA / UUIDv7"| PG[("PostgreSQL 16 (:5432)")]
    B <-->|"Spring Session (USER_ID)"| RD[("Redis 7 (:6379)")]
    B <-->|"OAuth2 / OIDC"| IDP["Google Identity & GitHub OAuth"]

    B -->|"HTTPS + X-Cluster-Token"| CF["Cloudflare Zero Trust Edge (master.aslouneyahya.com)"]
    U -->|"Dashboard Cluster P2P"| CF

    CF <-->|"cloudflared Replica + Gossip"| P1["node-pi-01 (PEER :5000 + KVM)"]
    CF <-->|"cloudflared Replica + Gossip"| P2["node-pi-02 (PEER :5000 + KVM)"]
    CF <-->|"cloudflared Replica + Gossip"| P3["node-pi-03 (PEER :5000 + KVM)"]
```

### 3.2. Découpage des Services Docker (`docker-compose.yml`)

| Service | Image / Build | Port(s) | Rôle Principal |
| :--- | :--- | :---: | :--- |
| **`nginx`** | `nginx:alpine` | `80`, `443` | Redirection HTTP→HTTPS, terminaison TLS 1.2/1.3, headers HSTS/CSP/X-Frame-Options, proxy `/api/` → `backend:8080` et `/` → `frontend:5173` (avec WebSocket HMR) |
| **`backend`** | `eclipse-temurin:21-jre-alpine` (build `maven:3.9`) | `8080` (interne) | API REST Auth/OAuth2/VMs, sécurité Spring 6, Bucket4j, client HTTP vers Cloudflare/Cluster |
| **`frontend`** | `node:20-alpine` (Vite) | `5173` (interne) | SPA React 18 (`LoginPage`, `DashboardPage`, `VmManager`, logs live, terminal SSH) |
| **`db`** | `postgres:16-alpine` | `5432` (interne) | Stockage relationnel ACID (`users`, `oauth_identities`, `virtual_machines`, `vm_logs`) |
| **`redis`** | `redis:7-alpine` | `6379` (interne) | Persistance des sessions HTTP (`auth:session`, TTL `30m`) et pont OAuth2↔REST |

---

## 4. Étude Détaillée Sprint par Sprint (Sprints 1 à 6)

### 4.1. Sprint 1 — Socle d'Authentification Sécurisée & Docker
* **Normes appliquées :** **NIST SP 800-63B** & **OWASP ASVS**.
* **Hachage cryptographique ([`SecurityConfig.java`](backend/src/main/java/ma/inpt/cloud/config/SecurityConfig.java)) :**
  * Encodeur `Argon2PasswordEncoder(16, 32, 1, 65_536, 3)` via `bcpkix-jdk18on` (`1.78.1`) : sel `16` octets, empreinte `32` octets, parallélisme `1`, coût mémoire `64 MiB`, `3` itérations.
* **Anti-énumération & temps constant ([`AuthService.java`](backend/src/main/java/ma/inpt/cloud/auth/service/AuthService.java)) :**
  * Lors d'un `login()` sur un email inexistant, `passwordEncoder.encode("dummy-password-to-prevent-timing-attack")` est exécuté pour égaliser la latence CPU avec celle d'un vrai contrôle Argon2id.
  * Côté UI ([`LoginPage.jsx`](frontend/src/pages/LoginPage.jsx)), les messages contenant `email`, `not found`, `user`, `account` ou `exist` sont filtrés au profit d'un message générique.
* **Rate Limiting ([`RateLimitService.java`](backend/src/main/java/ma/inpt/cloud/auth/service/RateLimitService.java)) :**
  * Algorithme *Token Bucket* (**Bucket4j 8.10.1**) par clé `<ip>:<email>` : capacité `5` jetons, recharge `5` jetons / `60s` (`refillGreedy`). Dépassement → HTTP `429 Too Many Requests`.
* **Règles d'inscription (`register`) :**
  * Normalisation `trim().toLowerCase()`, unicité email (`409 Conflict`), rejet si le mot de passe contient la partie locale avant `@` (`400 Bad Request`).
* **Sessions Redis 7 & Durcissement HTTP :**
  * L'attribut `USER_ID` (UUIDv7) est écrit en session ; protection `sessionFixation().migrateSession()`.
  * En-têtes Nginx ([`nginx.conf`](nginx/nginx.conf)) et Spring : `Strict-Transport-Security` (`63072000s`), `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: strict-origin-when-cross-origin`.
* **Données initiales ([`SeedRunner.java`](backend/src/main/java/ma/inpt/cloud/util/SeedRunner.java)) :** profil `seed` idempotent créant `admin@inpt.ma` (`Admin1234!`) et `demo@inpt.ma` (`Demo1234!`).

---

### 4.2. Sprint 2 — Orchestration Edge & Nœud Maître Physique (Raspberry Pi 4)
* **Connectivité Zero Trust :** installation de `cloudflared` (ARM64) sur le Raspberry Pi 4 pour exposer `:5000` sur `https://master.aslouneyahya.com` sans ouvrir de ports sur la box/pare-feu.
* **Machine à états & Cycle de vie VM ([`VmStatus.java`](backend/src/main/java/ma/inpt/cloud/vm/VmStatus.java), [`VmService.java`](backend/src/main/java/ma/inpt/cloud/vm/service/VmService.java)) :**
  * États : `PENDING` → `PROVISIONING` → `RUNNING` / `STOPPED` / `FAILED` / `TERMINATED`.
  * Contrôles métier : quota strict `MAX_VMS_PER_USER = 5`, OS autorisés (`Ubuntu 22.04 LTS`, `Debian 12 Bookworm`, `Alpine Linux 3.19`), clé publique SSH ou mot de passe initial obligatoire, ports pare-feu par défaut `22`.
* **Contrôle pré-vol hardware & Rollback Anti-OOM :**
  * Avant toute création, vérification de la RAM disponible réelle sur le Pi (`free -m`). En cas de dépassement (ex. demande de 4 Go sur un Pi n'ayant que 3,25 Go disponibles) ou d'échec réseau/script, la VM est marquée `FAILED` avec `errorMessage` explicite et les ressources sont libérées.

---

### 4.3. Sprint 3 — Télémétrie Temps Réel, Logs AWS-Style & Web SSH
* **Sondes matérielles natives ([`check_health.sh`](cluster-node/scripts/check_health.sh)) :**
  * Modèle (`/proc/device-tree/model`), Uptime (`uptime -p`), Cœurs (`nproc`), Load (`1m` via `/proc/loadavg`), Température SoC (`/sys/class/thermal/thermal_zone0/temp ÷ 1000`), RAM totale/utilisée/disponible (`free -m`), Disque (`df -m /`), nombre de dossiers VMs actifs.
* **Journalisation structurée style AWS CloudWatch ([`VmLog.java`](backend/src/main/java/ma/inpt/cloud/vm/VmLog.java), [`VmLiveLogsModal.jsx`](frontend/src/components/VmLiveLogsModal.jsx)) :**
  * Jalons horodatés : `VALIDATION`, `RESOURCE_ALLOCATION`, `STORAGE_INIT`, `CLOUD_INIT`, `NETWORK_SETUP`, `DISPATCH_EDGE`, `DHCP_LEASE`, `BOOT_COMPLETE`, avec filtrage par sévérité (`INFO`/`WARN`/`ERROR`), auto-scroll et export `.log`.
* **Console Web SSH Isolée ([`VmTerminalModal.jsx`](frontend/src/components/VmTerminalModal.jsx), [`exec.sh`](cluster-node/scripts/exec.sh)) :**
  * Exécution via `POST /api/vms/{id}/exec` acheminée vers le Pi hébergeant l'instance : `exec.sh` tente d'abord `ssh root@<VM_IP>` si le port 22 répond, sinon le socket série QEMU (`console.sock` via `socat`), en vérifiant que la VM est bien en état `RUNNING` (zéro fuite shell vers l'hôte).

---

### 4.4. Sprint 4 — Cluster Multi-Nœuds (Master / Worker) & Virtualisation Matérielle KVM
* **Architecture *Outbound Tunnel Task Queue* ([`SPRINT4_README.md`](SPRINT4_README.md)) :**
  * Pour contourner l'*AP Client Isolation* du Wi-Fi campus, les Workers ne reçoivent aucune requête entrante du Master : ils effectuent un **long-polling sortant** toutes les `1.5s` sur `POST /api/nodes/{node_id}/poll` via Cloudflare Tunnel, exécutent la tâche KVM localement et acquittent via `POST /api/nodes/tasks/{task_id}/complete`.
* **Virtualisation Matérielle KVM & QCOW2 ([`provision_kvm.sh`](cluster-node/scripts/provision_kvm.sh), [`power_kvm.sh`](cluster-node/scripts/power_kvm.sh), [`deprovision_kvm.sh`](cluster-node/scripts/deprovision_kvm.sh)) :**
  * Lancement `qemu-system-aarch64 -M virt -enable-kvm -cpu host -m <RAM>M -smp <CPU> -drive file=disk.qcow2,if=virtio,format=qcow2 -chardev socket,...,path=console.sock -netdev user,id=net0 -device virtio-net-pci,netdev=net0 -daemonize -pidfile qemu.pid`.
  * Disques différentiels **QCOW2 Copy-on-Write** (`< 0.2s`) adossés à des images de base partagées (`/var/lib/inpt-cloud/images/{ubuntu,debian,alpine}-base.qcow2`).
  * Injection **Cloud-Init** (`user-data` compilé en `seed.iso` via `cloud-localds`) pour hostname, clé SSH et mot de passe.
  * Adressage privé `10.244.<hash_noeud>.<vm>` et fichier d'état `/var/lib/inpt-cloud/vms/<VM_ID>/vm.conf`.
* **Least-Loaded Scheduler :** sélection du nœud `ONLINE` ayant suffisamment de RAM libre et le plus faible `ram_usage_pct`.

---

### 4.5. Sprint 5 — Décentralisation 100 % Peer-to-Peer (`cluster-node`) & Haute Disponibilité

```mermaid
sequenceDiagram
    autonumber
    actor Admin as Administrateur / Jury
    participant CF as Cloudflare Zero Trust Edge
    participant Pi1 as node-pi-01 (PEER + cloudflared)
    participant Pi2 as node-pi-02 (PEER + cloudflared)
    participant Pi3 as node-pi-03 (PEER + cloudflared)

    Note over Pi1,Pi3: Synchronisation Gossip (toutes les 5s)
    Pi2->>CF: POST /api/nodes/heartbeat (metrics + hosted_vms)
    CF->>Pi1: Relais Round-Robin vers réplique saine
    Pi1->>Pi1: heartbeat_peer() + sauvegarde table locale
    Pi1-->>Pi2: 200 OK {peers: table_globale}
    Pi2->>Pi2: merge_peers() — Convergence anti Split-Brain

    Note over Admin,Pi3: Chaos Testing — Coupure physique de Pi 1
    Pi1--xPi1: Arrêt inpt-node + cloudflared
    Admin->>CF: GET https://master.aslouneyahya.com/dashboard
    CF->>Pi3: Bascule Edge transparente (0 downtime)
    Pi3->>Pi3: purge_stale_peers(180s) & statut Pi1 OFFLINE (>45s)
    Pi3-->>Admin: Hôte Actuel : node-pi-03 • HEALTHY (2/3 actifs)
```

* **Évolution progressive :**
  1. **US5.1 (`d0ff3d1`) :** scale-out multi-workers (`N > 1`), agrégation flotte (12 cœurs ARM Cortex-A72, 11 382 Mo RAM), simulateur [`simulate_multi_workers.py`](worker-node/simulate_multi_workers.py).
  2. **US5.2 (`39771ef`) :** file partagée (`shared_tasks`), **Watchdog** récupérant les tâches bloquées (`> 18s`) ou sur nœud mort (`> 25s`), et module d'élection Multi-Master HA ([`docs/MULTI_MASTER_HA.md`](docs/MULTI_MASTER_HA.md), [`master-node/app/ha.py`](master-node/app/ha.py) : sonde `3s`, seuil `3` échecs, backoff prioritaire `max(0.2, (100 - priority) * 0.05)`).
  3. **US5.3 & US5.4 — Démon Universel P2P [`cluster-node/`](cluster-node/app/main.py) :**
     * Tous les Raspberry Pi exécutent exactement le même code et le même rôle **`PEER`** sur `:5000`, installé en 1 commande via [`install_node.sh`](cluster-node/install_node.sh) (QEMU/KVM + venv FastAPI + `cloudflared.service` + `inpt-node.service`).
     * **Gossip (`merge_peers` dans [`mesh.py`](cluster-node/app/mesh.py)) :** échange de la table `peers` dans la réponse de chaque heartbeat et fusion par horodatage le plus récent.
     * **Garbage Collector distribué (`purge_stale_peers(180.0)`) :** purge des nœuds silencieux depuis `> 180s` et rejet dans `merge_peers()` de toute entrée expirée pour empêcher la résurrection de zombies.
     * **Observabilité d'hôte actif ([`dashboard.py`](cluster-node/app/dashboard.py)) :** badge vert émeraude `📍 HÔTE ACTIF` / `PEER (HÔTE)` indiquant quel Pi physique sert la requête (`node-pi-01` → bascule sur `node-pi-03` après arrêt de Pi 1, documenté dans [`SPRINT5_README.md`](SPRINT5_README.md)).

---

### 4.6. Sprint 6 — Authentification Fédérée OAuth2 / OIDC (Google & GitHub) & Liaison Explicite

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

    User->>UI: Clic "Continue with Google" / "Continue with GitHub"
    UI->>Nginx: GET /api/auth/oauth2/authorization/{provider}
    Nginx->>Spring: OAuth2ProviderAvailabilityFilter -> Redirect 302
    Spring-->>User: Écran de consentement Google / GitHub
    User->>Provider: Authentification & Consentement
    Provider-->>Nginx: GET /api/auth/login/oauth2/code/{provider}?code=...&state=...
    Nginx->>Spring: Échange code -> token + vérification email
    Spring->>DB: Lookup (provider, provider_subject)
    alt Nouvel utilisateur (email libre)
        Spring->>DB: Création User (ACTIVE) + OAuthIdentity
        Spring->>Redis: Écriture USER_ID (cookie SameSite=Lax)
        Spring-->>User: 302 -> /dashboard?oauth=success
    else Email déjà utilisé par compte local non lié
        Spring-->>User: 302 -> /login?oauth=link-required (Zéro session)
    end
```

* **Points architecturaux clés ([`SPRINT6_README.md`](SPRINT6_README.md)) :**
  * **Routing proxy unifié :** endpoints placés sous `/api/auth/oauth2/authorization/*` et `/api/auth/login/oauth2/code/*` pour traverser Nginx et Vite sans nouvelle règle proxy.
  * **Configuration tolérante aux secrets absents :** [`OAuth2ClientConfiguration.java`](backend/src/main/java/ma/inpt/cloud/config/OAuth2ClientConfiguration.java) & [`ConfigurableClientRegistrationRepository.java`](backend/src/main/java/ma/inpt/cloud/config/ConfigurableClientRegistrationRepository.java) n'enregistrent Google/GitHub que si `client-id` et `client-secret` sont non vides ; [`OAuth2ProviderAvailabilityFilter.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2ProviderAvailabilityFilter.java) redirige proprement vers `/login?oauth=unavailable` sinon.
  * **Validation stricte GitHub :** [`GitHubOAuth2UserService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserService.java) interroge `https://api.github.com/user/emails` et exige `primary=true && verified=true`.
  * **Politique Anti-Account Takeover ([`OAuthAccountService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthAccountService.java)) :**
    * Résolution des utilisateurs récurrents par `(provider, provider_subject)` (jamais par email seul).
    * Refus de liaison silencieuse si l'email existe déjà (`OAuthAccountLinkRequiredException`).
    * Liaison explicite uniquement via session locale active (`POST /api/auth/link/{provider}` dans [`OAuthLinkController.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthLinkController.java) avec fenêtre d'intention de `10 min` dans [`OAuthSessionAttributes.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuthSessionAttributes.java)).
    * Refus de conflit (`OAuthIdentityConflictException`) si l'identité externe ou son email appartient à un autre compte.
  * **Pont de session & Cookie :** [`OAuth2AuthenticationSuccessHandler.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandler.java) écrit `AuthService.SESSION_USER_ID_KEY` (`USER_ID`) en session Redis ; `server.servlet.session.cookie.same-site: lax` dans [`application.yml`](backend/src/main/resources/application.yml) permet l'envoi du cookie lors du retour cross-site en `GET`.
  * **UI React WCAG 2.1 AA :** [`LoginPage.jsx`](frontend/src/pages/LoginPage.jsx) (contraste renforcé, cibles `>= 44px`, `:focus-visible`, messages d'erreur récupérables) et [`DashboardPage.jsx`](frontend/src/pages/DashboardPage.jsx) (carte `Connected Sign-In Providers` avec statut `Linked` et boutons `Link Google` / `Link GitHub`).

---

## 5. Modèle de Données & Persistance Hybride

### 5.1. Schéma Relationnel PostgreSQL 16 (`authdb`)

```mermaid
erDiagram
    USERS ||--o{ OAUTH_IDENTITIES : "possède (0..N)"
    USERS ||--o{ VIRTUAL_MACHINES : "propriétaire (0..N)"
    VIRTUAL_MACHINES ||--o{ VM_LOGS : "journalise (0..N)"

    USERS {
        uuid id PK "UUIDv7"
        varchar email UK "max 254, lowercase"
        varchar password_hash "Argon2id"
        varchar status "ACTIVE | PENDING_VERIFICATION"
        int failed_login_attempts
        timestamp lockout_until
        timestamp created_at
        timestamp updated_at
    }

    OAUTH_IDENTITIES {
        uuid id PK "UUIDv7"
        varchar provider "google | github"
        varchar provider_subject "sub | id"
        uuid user_id FK
        timestamp created_at
    }

    VIRTUAL_MACHINES {
        uuid id PK "UUIDv7"
        varchar name
        uuid owner_id FK
        varchar os
        int cpu
        int ram_mb
        int disk_gb
        varchar status "PENDING..TERMINATED"
        varchar ip_address
        varchar ssh_public_key
        varchar initial_password
        varchar firewall_rules
        varchar node_id
        varchar error_message
    }

    VM_LOGS {
        uuid id PK
        uuid vm_id FK
        varchar stage
        varchar level
        varchar message
        timestamp timestamp
    }
```

### 5.2. Persistance Locale sur Chaque Raspberry Pi (`/var/lib/inpt-cloud/`)

```text
/var/lib/inpt-cloud/
├── cluster_peers.json              # Registre P2P persisté et synchronisé par Gossip
├── images/                         # Images Golden en lecture seule (partagées CoW)
│   ├── alpine-base.qcow2
│   ├── debian-base.qcow2
│   └── ubuntu-base.qcow2
└── vms/
    └── <VM_UUID>/
        ├── disk.qcow2              # Disque différentiel CoW (< 0.2s)
        ├── user-data               # Configuration Cloud-Init
        ├── seed.iso                # ISO Cloud-Init générée par cloud-localds
        ├── console.sock            # Socket série UNIX QEMU
        ├── qemu.pid                # PID du processus qemu-system-aarch64
        └── vm.conf                 # Métadonnées (ID, NAME, OS, CPU, RAM_MB, DISK_GB, IP, NODE, STATUS)
```

---

## 6. Catalogue Exhaustif des APIs & Protocoles

### 6.1. Control Plane REST (`https://localhost/api/...`)

| Domaine | Méthode & Route | Accès | Statuts / Contrat |
| :--- | :--- | :---: | :--- |
| **Auth Locale** | `POST /api/auth/register` | Public | `201` email / `409` doublon / `400` mot de passe proche de l'email / `422` validation |
| **Auth Locale** | `POST /api/auth/login` | Public | `200` `{email}` + cookie Redis `USER_ID` / `401` / `403` inactif / `429` Bucket4j |
| **Auth Locale** | `POST /api/auth/logout` | Session | `200` invalidation session Redis |
| **Auth Locale** | `GET /api/auth/me` | Session | `200` `{email, status}` / `401` / `404` |
| **OAuth2** | `GET /api/auth/oauth/status` | Public / Session | `200` `{providers: {google, github}, linkedProviders: [...]}` (zéro secret) |
| **OAuth2** | `GET /api/auth/oauth2/authorization/{provider}` | Public | `302` vers Google/GitHub ou `/login?oauth=unavailable` |
| **OAuth2** | `GET /api/auth/login/oauth2/code/{provider}` | Public | Callback → création/résolution compte → `USER_ID` en Redis → `302 /dashboard` |
| **OAuth2** | `POST /api/auth/link/{provider}` | Session | `200` `{authorizationUrl}` / `401` / `403` / `400` / `503` |
| **VMs** | `POST /api/vms`, `GET /api/vms`, `GET /api/vms/{id}` | Session | Provisionnement (quota 5 VMs) et lecture isolée par `ownerId` |
| **VMs** | `POST /api/vms/{id}/start\|stop\|restart`, `DELETE /api/vms/{id}` | Session | Cycle de vie KVM |
| **VMs** | `GET /api/vms/{id}/logs`, `POST /api/vms/{id}/exec` | Session | Streaming logs `VmLogDto` & exécution Web SSH |
| **Cluster** | `GET /api/vms/cluster/nodes`, `GET /api/vms/cluster/capacity` | Session / Proxy | Agrégation de la flotte Raspberry Pi |

### 6.2. Plan Edge P2P (`https://master.aslouneyahya.com/...`)

| Méthode & Route | Auth | Description |
| :--- | :---: | :--- |
| `GET /health` | Public | Télémétrie hardware du nœud physique répondant (`ClusterHealthResponse`) |
| `GET /`, `GET /dashboard` | Public | Dashboard Web P2P sombre avec badge `HÔTE ACTIF` et modale d'inspection nœud |
| `GET /api/cluster/nodes`, `/api/cluster/capacity`, `/api/cluster/vms` | Public | État consolidé des pairs, capacité globale (`ClusterCapacityResponse`) et VMs |
| `POST /vms`, `POST /vms/{id}/action`, `DELETE /vms/{id}`, `POST /vms/{id}/exec` | Local / Cluster | Exécution KVM locale ou routage via `PeerMesh.forward_request()` |
| `POST /api/nodes/register`, `POST /api/nodes/heartbeat` | `X-Cluster-Token` | Enrôlement et diffusion 5s avec échange Gossip de la table `peers` |
| `POST /api/nodes/{node_id}/poll`, `POST /api/nodes/tasks/{task_id}/complete` | `X-Cluster-Token` | File de tâches dédiée/partagée avec reprise Watchdog (`18s`) |

---

## 7. Cartographie Complète du Code Source

| Dossier | Fichiers Principaux | Responsabilité |
| :--- | :--- | :--- |
| **`nginx/`** | `nginx.conf` | Terminaison TLS 1.2/1.3, HSTS/CSP, proxy `/api/` et WebSocket `/` |
| **`backend/.../auth/`** | `AuthController.java`, `AuthService.java`, `RateLimitService.java`, `dto/{ApiResponse,LoginRequest,RegisterRequest}.java` | Auth Argon2id, Bucket4j, validation Bean Validation, session `USER_ID` |
| **`backend/.../auth/oauth/`** | `OAuthAccountService.java`, `GitHubOAuth2UserService.java`, `OAuthLinkController.java`, `OAuth2ProviderAvailabilityFilter.java`, `OAuth2AuthenticationSuccessHandler.java`, `OAuth2AuthenticationFailureHandler.java`, `OAuthSessionAttributes.java`, 3 exceptions dédiées | OAuth2/OIDC Google & GitHub, vérification email, liaison explicite et pont Redis |
| **`backend/.../config/`** | `SecurityConfig.java`, `OAuth2ClientConfiguration.java`, `ConfigurableClientRegistrationRepository.java` | Chaîne Spring Security 6, CORS, headers et enregistrement conditionnel |
| **`backend/.../user/`** | `User.java`, `UserRepository.java`, `AccountStatus.java`, `OAuthIdentity.java`, `OAuthIdentityRepository.java` | Entités JPA utilisateurs et identités externes (UUIDv7) |
| **`backend/.../vm/`** | `VmController.java`, `VmService.java`, `Vm.java`, `VmStatus.java`, `VmLog.java`, `VmRepository.java`, `VmLogRepository.java`, `dto/*` | Gestion cycle de vie VMs, quotas, logs et console Web SSH |
| **`frontend/src/`** | `App.jsx`, `api/{auth,vms}.js`, `pages/{LoginPage,DashboardPage}.jsx`, `components/{VmManager,VmLiveLogsModal,VmTerminalModal}.jsx` | SPA React 18 (login hybride, gestion providers, VMs, logs, terminal) |
| **`cluster-node/`** | `app/{main,mesh,dashboard,image_manager,schemas,config}.py`, `install_node.sh`, `inpt-node.service`, `scripts/{check_health,provision_kvm,power_kvm,deprovision_kvm,exec}.sh` | Démon P2P homogène, Gossip, GC TTL 180s, KVM/QCOW2/Cloud-Init, `cloudflared` |
| **`master-node/` & `worker-node/`** | `ha.py`, `nodes.py`, `agent.py`, `simulate_multi_workers.py` | Implémentation historique Sprint 4, module HA Multi-Master et simulateur N-workers |
| **`tests/` & `backend/src/test/`** | 4 suites Python (`test_*.py`) + 8 suites JUnit 5 (`*Test.java`) | 46 tests automatisés couvrant Auth, OAuth2, Pool P2P, Gossip, GC et HA |

---

## 8. Journal des Problèmes Rencontrés & Résolutions d'Ingénierie

| # | Incident / Blocage | Cause Racine Identifiée | Solution Appliquée |
| :-: | :--- | :--- | :--- |
| 1 | **Blocage LAN inter-nœuds sur le campus** | Politique *AP Client Isolation* du Wi-Fi INPT | Communications 100 % sortantes HTTPS via Cloudflare Tunnel (*Outbound Task Queue* + Gossip) |
| 2 | **Échecs `apt-get` 404 & IPv6 sur Raspberry Pi** | Miroir `bullseye-security` déprécié et IPv6 défaillant sur le réseau | `Acquire::ForceIPv4 "true"`, désactivation du dépôt obsolète, purge `/var/lib/apt/lists/*` |
| 3 | **HTTP 502 lors du test de panne Pi 1** | Arrêt de `inpt-node` seul en laissant `cloudflared` actif (routage vers `:5000` fermé) | Arrêt conjoint de `inpt-node` et `cloudflared` → bascule Edge instantanée vers Pi 2 / Pi 3 |
| 4 | **Split-Brain sous Cloudflare Round-Robin** | Heartbeats distribués sur différents Pi sans partage d'état | Protocole **Gossip (`merge_peers`)** renvoyant et fusionnant la table `peers` à chaque heartbeat |
| 5 | **Nœud fantôme `worker-pi-02` sur le dashboard** | Ancien daemon Sprint 4 resté actif sur Pi 3 + masquage UI `.replace("worker-", "node-")` | Arrêt du vieux service sur Pi 3, affichage brut du `node_id` et **GC TTL 180s** (`purge_stale_peers`) |
| 6 | **Chemins `/oauth2/**` non routés par les proxys** | Nginx et Vite ne transfèrent que `/api/` vers Spring Boot | Routes OAuth2 placées sous `/api/auth/oauth2/**` et `/api/auth/login/oauth2/code/*` |
| 7 | **Session OAuth ignorée par `/me` & cookie perdu** | `/me` lit `USER_ID` (pas seulement le principal) et `SameSite=Strict` bloque le retour `GET` | `OAuth2AuthenticationSuccessHandler` écrit `USER_ID` + `same-site: lax` dans `application.yml` |
| 8 | **`BeanCreationException` & 500 sans secrets OAuth** | Double constructeur sans `@Autowired` dans `GitHubOAuth2UserService` + absence de secrets | `@Autowired` ajouté + `OAuth2ProviderAvailabilityFilter` redirigeant vers `/login?oauth=unavailable` |

---

## 9. Matrice de Validation, Tests Automatisés & Preuves Visuelles

### 9.1. Suites de Tests Automatisés (46 / 46 Réussis)

| Suite | Cible | Nb Tests | Résultat |
| :--- | :--- | :---: | :---: |
| [`AuthControllerRegressionTest`](backend/src/test/java/ma/inpt/cloud/auth/AuthControllerRegressionTest.java) | Contrats `/register`, `/login`, `/logout`, `/me` | 3 | **PASS** |
| [`OAuthFlowWebMvcTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuthFlowWebMvcTest.java) | Redirections Google/GitHub, `/oauth/status`, `/link/{provider}` | 4 | **PASS** |
| [`UnconfiguredOAuthWebMvcTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/UnconfiguredOAuthWebMvcTest.java) | Repli sûr quand les secrets OAuth sont absents | 1 | **PASS** |
| [`OAuthAccountServiceTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuthAccountServiceTest.java) | 1er sign-in, refus liaison silencieuse, conflits | 5 | **PASS** |
| [`GitHubOAuth2UserServiceTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserServiceTest.java) | Email `primary+verified`, rejet non vérifié, erreurs API | 3 | **PASS** |
| [`OAuth2AuthenticationSuccessHandlerTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandlerTest.java) | Pont `USER_ID`, liaison explicite, rejets | 7 | **PASS** |
| [`OAuth2AuthenticationFailureHandlerTest`](backend/src/test/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationFailureHandlerTest.java) | Échec login vs échec liaison sans casser session locale | 2 | **PASS** |
| [`OAuth2ClientConfigurationTest`](backend/src/test/java/ma/inpt/cloud/config/OAuth2ClientConfigurationTest.java) | Enregistrement conditionnel et URI `/api/auth/...` | 2 | **PASS** |
| [`test_us51_multi_worker_scaleout.py`](tests/test_us51_multi_worker_scaleout.py) | Enrôlement multi-workers & agrégation capacité | 3 | **PASS** |
| [`test_us52_decentralized_pool.py`](tests/test_us52_decentralized_pool.py) | Pool partagé, RAM-aware claiming & Watchdog | 5 | **PASS** |
| [`test_ha_leader_election.py`](tests/test_ha_leader_election.py) | Détection panne, jitter backoff & anti split-brain | 5 | **PASS** |
| [`test_unified_peer_node.py`](tests/test_unified_peer_node.py) | Maillage P2P, Gossip `merge_peers` & GC `purge_stale_peers` | 6 | **PASS** |

* **Build Frontend Production (`vite build`) :** `95 modules transformed` en `1.95s`.
* **Vérifications Live End-to-End :**
  * **Cluster P2P (`https://master.aslouneyahya.com`) :** 3 Raspberry Pi 4 actifs, arrêt de `node-pi-01` → bascule transparente vers `node-pi-03` (VMs KVM actives préservées).
  * **OAuth2 (`https://localhost`) :** connexion locale `admin@inpt.ac.ma`, **Google Sign-In**, **GitHub Sign-In** et carte `Connected Sign-In Providers` validés en navigateur.

### 9.2. Index des Rapports & Galeries de Preuves
* **Vue d'ensemble & Démarrage rapide :** [`README.md`](README.md)
* **Product Backlog Agile :** [`BACKLOG.md`](BACKLOG.md)
* **Sprint 4 (Cluster KVM Multi-Nœuds — 8 captures) :** [`SPRINT4_README.md`](SPRINT4_README.md) • [`screenshots/sprint4/README.md`](screenshots/sprint4/README.md)
* **Sprint 5 (Cluster 100 % P2P & Failover — 2 captures) :** [`SPRINT5_README.md`](SPRINT5_README.md) • [`screenshots/sprint5/README.md`](screenshots/sprint5/README.md)
* **Sprint 6 (Google OIDC & GitHub OAuth2 — 5 captures) :** [`SPRINT6_README.md`](SPRINT6_README.md) • [`screenshots/sprint6/README.md`](screenshots/sprint6/README.md)
* **Architecture HA Multi-Master :** [`docs/MULTI_MASTER_HA.md`](docs/MULTI_MASTER_HA.md)

---

## 10. Spécifications Algorithmiques Internes (P2P, KVM & OAuth2)

### 10.1. Ordonnanceur Décentralisé & File de Tâches (`PeerMesh` dans `cluster-node/app/mesh.py`)
1. **Placement (*Least-Loaded Scheduler* — `schedule_best_node`) :**
   * Agrège le nœud local (`get_health()`) et tous les pairs connus (`self.peers`), en exécutant d'abord `purge_stale_peers(180.0)`.
   * Si `target_node_id` est fourni et `ONLINE`, route vers ce nœud (`is_local = (n["node_id"] == self.node_id)`).
   * Sinon, filtre les pairs `ONLINE` disposant d'au moins `ram_mb` libres (`ram_total_mb - ram_used_mb >= ram_mb`), puis trie par `ram_usage_pct` croissant ; à défaut de candidat distant, bascule sur le nœud local.
2. **Découverte d'instance (`find_node_for_vm`) :**
   * Inspecte d'abord le disque local (`/var/lib/inpt-cloud/vms/<vm_id>/vm.conf`).
   * Sinon, parcourt les listes `hosted_vms` diffusées dans les heartbeats des pairs (`vm_id` ou `name`) pour identifier le propriétaire exact.
3. **Propagation des ordres & Watchdog (`forward_request`, `poll_tasks`, `_recover_stalled_tasks`) :**
   * Chaque opération distante génère un `task_id` UUIDv4 et un `threading.Event` (timeout `25.0s`).
   * Si le pair cible est `ONLINE`, la tâche entre dans `pending_tasks[target_node_id]`, sinon dans `shared_tasks`.
   * Les pairs scrutent localement puis via `POST /api/nodes/{node_id}/poll`. Toute tâche réclamée dans `claimed_tasks` depuis plus de **`18.0s`** sans acquittement est automatiquement remise en tête de `shared_tasks` par `_recover_stalled_tasks()`.

### 10.2. Convergence Gossip & Garbage Collector TTL (`mesh.py` & `main.py`)
* **Diffusion Heartbeat (`peer_heartbeat_broadcast_loop`) :** toutes les `5s`, chaque nœud lit ses sondes matérielles et ses VMs locales (`dashboard.get_deployed_vms()`), met à jour son registre local et envoie `POST https://master.aslouneyahya.com/api/nodes/heartbeat`.
* **Synchronisation Gossip (`merge_peers`) :** la réponse HTTP `200 OK` du heartbeat embarque le dictionnaire `peers` du nœud atteint par Cloudflare. Le récepteur ignore son propre `node_id`, rejette tout pair dont `last_heartbeat` date de plus de **`180.0s`**, ajoute les pairs inconnus et met à jour les pairs existants uniquement si l'horodatage distant est strictement plus récent (`r_hb > l_hb`).
* **Détection de panne & Purge :** un pair est affiché `OFFLINE` dès **`45s`** sans heartbeat dans `get_all()`, puis supprimé définitivement de `self.peers` et de `/var/lib/inpt-cloud/cluster_peers.json` au bout de **`180s`** par `purge_stale_peers()`.

### 10.3. Pipeline Asynchrone de Provisionnement (`VmService.java` & `provision_kvm.sh`)
1. **Côté Spring Boot (`VmService.createVm`) :**
   * Vérifie `countByOwnerIdAndStatusNot(ownerId, TERMINATED) < 5`, l'OS dans `SUPPORTED_OS`, et la présence d'une clé SSH ou mot de passe initial.
   * Persiste l'entité `Vm` en `PROVISIONING` (`UUIDv7`) + log `VALIDATION`, puis lance `triggerAsyncProvisioning(vmId)` via `CompletableFuture.runAsync`.
   * Après `1000ms` (commit transactionnel), journalise séquentiellement `RESOURCE_ALLOCATION`, `STORAGE_INIT`, `CLOUD_INIT`, `NETWORK_SETUP`, `DISPATCHING_NODE`, puis appelle `POST ${MASTER_NODE_URL}/vms` (header `X-Cluster-Token`, timeout `60s`). En cas d'exception, enregistre `PROVISIONING_FAILED` + `ROLLBACK` et passe la VM à `FAILED`.
2. **Côté Hyperviseur (`provision_kvm.sh`) :**
   * Contrôle `AVAIL_RAM=$(free -m | awk '/^Mem:/{print $7}')` (exit `2` si insuffisant).
   * Crée le disque différentiel `qemu-img create -f qcow2 -b "$BASE_IMG" -F qcow2 "$DISK_IMG" "${DISK}G"`.
   * Calcule l'IP privée déterministe par hôte : `SUBNET_OCTET = (16#${md5_hostname:0:2} % 100) + 1`, `IP = 10.244.${SUBNET_OCTET}.<10..159>`.
   * Génère `user-data` (`#cloud-config` avec `ssh_authorized_keys`, `plain_text_passwd`, `ssh_pwauth: true`) et `seed.iso` (`cloud-localds`), puis démarre `qemu-system-aarch64` en mode démon (`-daemonize -pidfile qemu.pid`).
   * **Isolation Web SSH (`exec.sh`) :** vérifie `STATUS=RUNNING` dans `vm.conf`, puis tente `nc -z -w 1 "$VM_IP" 22` → `ssh root@$VM_IP "$CMD"`, sinon `socat - "UNIX-CONNECT:$CONSOLE_SOCK"`, sinon contrôle `qemu.pid` actif.

### 10.4. Sécurité OAuth2 & Nettoyage de Session (`OAuthSessionAttributes`)
* **Fenêtre d'intention de liaison :** `POST /api/auth/link/{provider}` enregistre `OAUTH_LINK_USER_ID`, `OAUTH_LINK_PROVIDER` et `OAUTH_LINK_REQUESTED_AT`, valides **`10 minutes`** (`LINK_INTENT_MAX_AGE_MILLIS = 600_000`).
* **Nettoyage strict des échecs :** `OAuthSessionAttributes.clearRejectedProviderAuthentication()` vide `SecurityContextHolder`, retire `SPRING_SECURITY_CONTEXT`, et **invalide la session HTTP** si aucun `USER_ID` local n'était présent — empêchant toute session anonyme résiduelle après refus ou annulation.
* **Validation des payloads (`schemas.py` & DTOs Java) :**
  * `RegisterRequest` : `@Email`, mot de passe `8–128` caractères.
  * `VmProvisionRequest` : `name` `3–50` caractères, `cpu` `1–4`, `ram_mb` `128–4096`, `disk_gb` `1–100`.

---

## 11. Annexe Opérationnelle : Runbook de Déploiement & Maintenance

### 11.1. Déploiement du Control Plane (Poste / Serveur Docker)
```bash
# 1. Configurer les secrets locaux (OAuth2 optionnel)
cp .env.example .env

# 2. Construire et démarrer les 5 services (Nginx, Backend, Frontend, PostgreSQL, Redis)
docker compose up -d --build

# 3. (Optionnel) Initialiser les comptes de démonstration (admin@inpt.ma / demo@inpt.ma)
docker compose run --rm -e SPRING_PROFILES_ACTIVE=seed backend

# 4. Vérifier la santé des services et de l'état OAuth
docker compose ps
curl -k -s https://localhost/api/auth/oauth/status
```

### 11.2. Provisionnement d'un Nœud Pair Raspberry Pi 4 (`cluster-node`)
```bash
# Sur chaque Raspberry Pi 4 (ARM64) :
git clone https://github.com/AslouneYahya/cloud-platform-inpt.git ~/cloud-platform-inpt
cd ~/cloud-platform-inpt/cluster-node
sudo ./install_node.sh node-pi-01 5000

# Vérifier les démons système et le maillage P2P :
sudo systemctl status inpt-node.service cloudflared.service
curl -s https://master.aslouneyahya.com/health
curl -s https://master.aslouneyahya.com/api/cluster/nodes
```

### 11.3. Exécution Complète des Tests Automatisés
```bash
# Backend Spring Boot + OAuth2 (27 tests dans Docker)
docker run --rm -v "${PWD}/backend:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test

# Frontend React / Vite (Build de production)
docker exec projetdinnovation-frontend-1 npm run build

# Cluster P2P, Pool Décentralisé & HA (19 tests Python)
python -m unittest discover -s tests -p "test_*.py" -v
```

---

## 12. Limites Connues & Perspectives d'Évolution (Sprint 7)

Consignées dans [`BACKLOG.md`](BACKLOG.md) pour la phase de durcissement continu :
1. **Suppression manuelle P2P (`POST /api/nodes/{node_id}/delete`) :** porter cette route (présente dans `master-node/app/main.py`) vers `cluster-node/app/main.py` avec propagation de *tombstones* Gossip pour le bouton `🗑️` (en complément du GC automatique à 180s).
2. **Remontée de l'IP LAN physique réelle (`eth0`/`wlan0`) :** remplacer `127.0.0.1` dans les heartbeats `cluster-node` lors des appels via Cloudflare Tunnel.
3. **Couplage bout-en-bout `VmService` ↔ `cluster-node` :** valider le provisionnement, le contrôle d'alimentation et le Web SSH depuis le portail React/Spring Boot directement sur le maillage P2P complet.
