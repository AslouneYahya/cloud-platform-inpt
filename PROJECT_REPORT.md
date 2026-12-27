# Rapport Global de Synthèse — INPT Cloud Platform (IaaS & Auth Service)

> **Projet d'Innovation — Institut National des Postes et Télécommunications (INPT, Rabat)**  
> **Étudiant :** Yahya ASLOUNE  
> **Encadrantes :** Pr. Safae DAHMANI & Pr. Kaouthar BOUSSELAM  
> **Dépôt GitHub :** [AslouneYahya/cloud-platform-inpt](https://github.com/AslouneYahya/cloud-platform-inpt)  
> **Période couverte :** 14 octobre 2026 (`1ccab6e`) → 27 décembre 2026 (`0732a78`) — **66 commits**, **6 Sprints livrés**

---

## 1. Résumé Exécutif

**INPT Cloud Platform** est une plateforme **IaaS (Infrastructure-as-a-Service)** complète conçue et déployée de zéro jusqu'à une exécution réelle sur matériel physique (**3 Raspberry Pi 4 ARM64**). Le projet réunit deux piliers d'ingénierie :

1. **Un Control Plane Web sécurisé (Docker Compose) :** portail React 18 / Vite derrière Nginx TLS 1.3, API Spring Boot 3.3 (Java 21) / Spring Security 6, persistance PostgreSQL 16 (identifiants UUIDv7) et sessions distribuées Redis 7, combinant authentification locale **Argon2id + Bucket4j** et connexion sociale **OAuth 2.0 / OIDC (Google & GitHub)** avec liaison explicite anti-prise de contrôle.
2. **Un Plan d'Exécution & Hyperviseur Edge décentralisé (Bare-Metal ARM64) :** parti d'un nœud maître unique, puis d'une topologie *Master/Workers*, le cluster a convergé vers une **architecture 100 % homogène Pair-à-Pair (`cluster-node`)** pilotant la virtualisation matérielle native **QEMU/KVM (`/dev/kvm`)**, reliée au monde public via **Cloudflare Tunnel Zero Trust (`https://master.aslouneyahya.com`)** sans ouverture de ports entrants et résistante à la perte d'un nœud physique sans coupure de service.

---

## 2. Architecture Technique de Bout en Bout

```mermaid
flowchart LR
    U["Navigateur / Jury"] -->|"HTTPS :443 (TLS 1.3, HSTS, CSP)"| N["Nginx Reverse Proxy"]
    N -->|"/"| F["Frontend React 18 + Vite"]
    N -->|"/api/**"| B["Backend Spring Boot 3.3 (Java 21)"]
    B <-->|"JPA / UUIDv7"| PG[("PostgreSQL 16")]
    B <-->|"Sessions USER_ID"| RD[("Redis 7")]
    B <-->|"OAuth2 / OIDC"| IDP["Google & GitHub Identity"]

    B -->|"HTTPS + X-Cluster-Token"| CF["Cloudflare Zero Trust Edge (master.aslouneyahya.com)"]
    U -->|"Dashboard Cluster P2P"| CF

    CF <-->|"Tunnel Replica + Gossip"| P1["node-pi-01 (PEER + KVM)"]
    CF <-->|"Tunnel Replica + Gossip"| P2["node-pi-02 (PEER + KVM)"]
    CF <-->|"Tunnel Replica + Gossip"| P3["node-pi-03 (PEER + KVM)"]
```

### Séparation des responsabilités
* **Control Plane (`docker-compose.yml`) :** gère l'authentification hybride (Argon2id + OAuth2), l'isolation multi-tenant, les quotas, la journalisation du cycle de vie des VMs (`VmLog`) et l'interface utilisateur.
* **Edge Hypervisor Plane (`cluster-node/`) :** s'exécute directement sur Raspberry Pi OS 64-bit (`systemd`) pour accéder sans couche de contention à `/dev/kvm`, `qemu-system-aarch64`, `qemu-img` (disques différentiels QCOW2 Copy-on-Write), `cloud-localds` et aux sondes matérielles Linux (`/sys/class/thermal`, `free -m`, `df`).

---

## 3. Évolution Chronologique du Projet (Sprints 1 à 6)

| Sprint | Thématique & Objectif | Réalisations Clés | Preuves & Livrables |
| :---: | :--- | :--- | :--- |
| **Sprint 1** | **Socle d'Authentification & Docker** | Hachage **Argon2id** (`m=65536, t=3, p=1`), protection force brute **Bucket4j** (5 req/min), anti-énumération à temps constant, sessions **Redis 7**, **PostgreSQL 16 (UUIDv7)**, stack 5 conteneurs derrière **Nginx TLS**. | [`README.md`](README.md), [`SecurityConfig.java`](backend/src/main/java/ma/inpt/cloud/config/SecurityConfig.java) |
| **Sprint 2** | **Orchestration Edge & Nœud Physique** | Liaison **Cloudflare Tunnel (`cloudflared`)** vers `master.aslouneyahya.com`, API **FastAPI** sous `systemd`, formulaire React de création de VM, contrôle matériel pré-vol (`free -m`) avec rollback anti-OOM. | [`README.md`](README.md), [`VmService.java`](backend/src/main/java/ma/inpt/cloud/vm/service/VmService.java) |
| **Sprint 3** | **Télémétrie Temps Réel, Logs & Web SSH** | Dashboard matériel sombre avec sondes réelles du Pi (température SoC, CPU, RAM, disque), jauges de consommation par VM, streaming de logs style **AWS CloudWatch**, console **Web SSH** interactive. | [`VmLiveLogsModal.jsx`](frontend/src/components/VmLiveLogsModal.jsx), [`VmTerminalModal.jsx`](frontend/src/components/VmTerminalModal.jsx) |
| **Sprint 4** | **Cluster Multi-Nœuds & KVM Natif** | Séparation *Master / Worker*, contournement du filtrage Wi-Fi campus (*AP Client Isolation*) via **Outbound Tunnel Task Queue** (Long-Polling), **Least-Loaded Scheduler**, virtualisation matérielle **`-enable-kvm -cpu host`** + QCOW2 CoW + Cloud-Init. | [`SPRINT4_README.md`](SPRINT4_README.md) (8 captures) |
| **Sprint 5** | **Cluster 100 % Décentralisé P2P (`cluster-node`)** | Élimination du SPOF : démon universel **`PEER`** sur les **3 Raspberry Pi 4**, répliques `cloudflared`, protocole **Gossip** (`merge_peers`), **Garbage Collector TTL 180s** (`purge_stale_peers`), file partagée + Watchdog (18s/25s), bascule zéro downtime validée en coupant `node-pi-01`. | [`SPRINT5_README.md`](SPRINT5_README.md) (2 captures + 19 tests Python) |
| **Sprint 6** | **Authentification OAuth2/OIDC (Google & GitHub)** | **Spring Security 6 OAuth2 Client**, `Google OIDC` + `GitHub OAuth2` (`/user/emails` `primary+verified`), entité `OAuthIdentity`, refus de liaison silencieuse par email + liaison explicite (`POST /api/auth/link/{provider}`), pont de session `USER_ID` Redis 7 (`SameSite=Lax`), UI React accessible. | [`SPRINT6_README.md`](SPRINT6_README.md) (5 captures + 27 tests Maven) |

*(Un **Sprint 7 optionnel** est consigné dans [`BACKLOG.md`](BACKLOG.md) pour des finitions d'outillage P2P : endpoint `POST /api/nodes/{node_id}/delete` avec tombstones Gossip et remontée de l'IP LAN physique `eth0`/`wlan0` dans `cluster-node`.)*

---

## 4. Choix d'Architecture et Justifications Technologiques

| Composant / Décision | Technologie Retenue | Justification Technique |
| :--- | :--- | :--- |
| **Reverse Proxy & Terminaison TLS** | **Nginx (Alpine)** | Faible empreinte mémoire, terminaison TLS 1.2/1.3, en-têtes HSTS (2 ans), `X-Frame-Options: DENY`, CSP et routage unifié `/api/` vers Spring Boot et `/` vers React. |
| **Control Plane & Sécurité** | **Spring Boot 3.3.2 (Java 21) + Spring Security 6** | Architecture multicouche robuste, gestion native OAuth2/OIDC, protection session-fixation (`migrateSession`) et séparation nette des couches métier. |
| **Cryptographie & Anti-Brute-Force** | **Argon2id (`BouncyCastle`) + Bucket4j 8.10** | Argon2id (profil OWASP : sel 16 o, hash 32 o, 64 MiB, 3 itérations) résiste aux attaques GPU/FPGA ; Bucket4j limite à 5 tentatives/min par couple `(IP, email)`. |
| **Identité Fédérée & Anti-Takeover** | **OAuth2 Client + `OAuthAccountService`** | Les utilisateurs de retour sont résolus par `(provider, provider_subject)` ; un email déjà existant n'est **jamais** lié silencieusement — l'utilisateur doit d'abord se connecter localement puis lier explicitement le fournisseur. |
| **Persistance & Sessions** | **PostgreSQL 16 (UUIDv7) + Redis 7** | PostgreSQL garantit l'intégrité ACID avec UUIDv7 ordonnés temporellement (performants pour les index B-Tree et non énumérables) ; Redis 7 (`spring-session-data-redis`, `SameSite=Lax`) stocke les sessions `USER_ID` avec révocation immédiate. |
| **Frontend Web** | **React 18 + Vite + Axios** | Interface réactive (`LoginPage.jsx`, `DashboardPage.jsx`, `VmManager.jsx`) avec `withCredentials: true`, états OAuth récupérables et accessibilité clavier (`:focus-visible`, cibles `>= 44px`). |
| **Démon Edge P2P** | **Python 3 + FastAPI + Uvicorn + Systemd** | Empreinte mémoire ~30 Mo sur Raspberry Pi 4, tâches asynchrones parallèles (heartbeats 5s, Gossip, polling de tâches) et redémarrage automatique via `inpt-node.service`. |
| **Virtualisation & Stockage** | **QEMU/KVM ARM64 + QCOW2 CoW + Cloud-Init** | Accélération matérielle directe `/dev/kvm` (`-enable-kvm -cpu host`), création de disque différentiel en `< 0.2s` économisant la carte SD, injection SSH/utilisateur via `cloud-localds`. |
| **Connectivité Campus & HA** | **Cloudflare Tunnel (`cloudflared` multi-répliques)** | Contourne l'*AP Client Isolation* du Wi-Fi universitaire et les pare-feux NAT via connexions HTTPS sortantes sans port entrant, tout en assurant la bascule automatique entre Pi survivants. |

---

## 5. Défis Techniques Rencontrés & Résolutions

1. **Isolation Wi-Fi universitaire (*AP Client Isolation*) :** les nœuds ne pouvaient pas s'appeler en pair-à-pair sur le LAN du campus.  
   *Solution :* passage exclusif par connexions sortantes HTTPS vers Cloudflare Tunnel (*Outbound Task Queue* en Sprint 4, puis répliques `cloudflared` + broadcast Gossip en Sprint 5).
2. **Split-Brain sous Cloudflare Round-Robin :** Cloudflare répartissant les heartbeats entre plusieurs Raspberry Pi, chaque Pi avait une vision partielle du cluster.  
   *Solution :* synchronisation **Gossip** (`merge_peers` dans [`mesh.py`](cluster-node/app/mesh.py)) embarquée dans les réponses `/api/nodes/heartbeat`, convergeant vers l'horodatage le plus récent.
3. **Nœud fantôme `worker-pi-02` & résurrection Gossip :** un ancien démon Worker Sprint 4 resté actif sur le Pi 3 continuait d'émettre et réapparaissait via Gossip.  
   *Solution :* arrêt du service obsolète sur le Pi 3, affichage strict du `node_id` réel sans masquage dans [`dashboard.py`](cluster-node/app/dashboard.py) et ajout du **Reaper TTL 180s** (`purge_stale_peers`).
4. **Erreurs APT 404 (`bullseye-security`) & IPv6 sur Raspberry Pi OS :** blocage de l'installation QEMU/KVM.  
   *Solution :* forçage IPv4 (`Acquire::ForceIPv4 "true"`), désactivation du miroir obsolète et nettoyage du cache dans [`install_worker.sh`](worker-node/install_worker.sh) / [`install_node.sh`](cluster-node/install_node.sh).
5. **Pont de session OAuth2 ↔ API REST existante & Proxy `/api` :** `/api/auth/me` et `/api/vms` lisent l'attribut de session `USER_ID`, et Nginx/Vite ne proxifient que `/api/`.  
   *Solution :* placement des routes OAuth2 sous `/api/auth/oauth2/**` et `/api/auth/login/oauth2/code/*`, `SameSite=Lax` pour le retour cross-site, et écriture de `USER_ID` dans [`OAuth2AuthenticationSuccessHandler.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2AuthenticationSuccessHandler.java).
6. **Démarrage Spring Boot & Fournisseurs non configurés :** double constructeur sans `@Autowired` dans `GitHubOAuth2UserService` et erreur 500 si les secrets OAuth étaient vides.  
   *Solution :* ajout de `@Autowired` sur [`GitHubOAuth2UserService.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/GitHubOAuth2UserService.java) et ajout de [`OAuth2ProviderAvailabilityFilter.java`](backend/src/main/java/ma/inpt/cloud/auth/oauth/OAuth2ProviderAvailabilityFilter.java) redirigeant proprement vers `/login?oauth=unavailable`.

---

## 6. Bilan de Validation & Tests

| Couche Vérifiée | Commande / Méthode | Résultat Observé |
| :--- | :--- | :--- |
| **Backend Spring Boot & OAuth2** | `docker run --rm -v "${PWD}/backend:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test` | **27 / 27 tests réussis** (0 échec, 0 erreur) |
| **Frontend React / Vite** | `docker exec projetdinnovation-frontend-1 npm run build` | **Build production réussi** (`95 modules transformed`, `1.95s`) |
| **Cluster P2P, HA & Pool Python** | `python -m unittest discover -s tests -p "test_*.py"` | **19 / 19 tests réussis** (`0.169s`) |
| **Cluster Matériel 3× Raspberry Pi 4** | Chaos testing live sur `https://master.aslouneyahya.com/dashboard` | **3/3 nœuds `ONLINE`**, bascule transparente vers `node-pi-03` à l'arrêt de `node-pi-01` |
| **Authentification OAuth2 Live** | Tests navigateur & HTTPS sur `https://localhost` | Connexion locale (`admin@inpt.ac.ma`), **Google Sign-In**, **GitHub Sign-In** et liaison dashboard validés |

---

## 7. Index Rapide des Documents du Dépôt

* **Vue d'ensemble & Démarrage rapide :** [`README.md`](README.md)
* **Suivi Agile & User Stories :** [`BACKLOG.md`](BACKLOG.md)
* **Rapport Sprint 4 (Cluster KVM Multi-Nœuds) :** [`SPRINT4_README.md`](SPRINT4_README.md)
* **Rapport Sprint 5 (Cluster 100 % P2P & Failover) :** [`SPRINT5_README.md`](SPRINT5_README.md)
* **Rapport Sprint 6 (OAuth2 Google & GitHub) :** [`SPRINT6_README.md`](SPRINT6_README.md)
* **Architecture Haute Disponibilité Multi-Master :** [`docs/MULTI_MASTER_HA.md`](docs/MULTI_MASTER_HA.md)
