# INPT Cloud Platform — IaaS & Auth Service

> Plateforme Cloud d'Infrastructure (IaaS) avec **authentification hybride sécurisée (Argon2id + OAuth2/OIDC Google & GitHub)** et **orchestration décentralisée Peer-to-Peer (`cluster-node`)** de Machines Virtuelles KVM sur cluster physique Raspberry Pi 4 ARM64.

📚 **Documentation & Rapports :** [Product Backlog](BACKLOG.md) • [Sprint 4 (Cluster KVM Multi-Nœuds)](SPRINT4_README.md) • [Sprint 5 (Cluster 100 % P2P & Failover)](SPRINT5_README.md) • [Sprint 6 (OAuth2 Google & GitHub)](SPRINT6_README.md)

---

## 📸 Aperçu & Captures d'écran

### 1. Authentification Sécurisée (US1)
Page de connexion conforme aux normes **NIST SP 800-63B** et **OWASP ASVS** (Argon2id, anti-énumération, limitation de débit).

![Page de connexion](screenshots/login-page.png)

---

### 2. Tableau de Bord & Suivi des VMs (US2)
Suivi en direct des instances déployées, adresses IP privées, nœuds Raspberry Pi assignés et commandes d'accès SSH.

![Tableau de bord](screenshots/dashboard-view.png)

---

### 3. Formulaire de Déploiement de Machine Virtuelle
Sélection de l'OS (Ubuntu, Debian, Alpine), allocation des ressources (vCPU, RAM, Disque), méthode d'accès (SSH / Mot de passe) et règles de pare-feu.

![Création d'une VM](screenshots/vm-creation-modal.png)

---

### 4. Provisionnement Asynchrone en Cours
Allocation asynchrone sur le cluster avec mécanisme automatique de rollback en cas d'erreur ou ressources insuffisantes.

![Déploiement en cours](screenshots/vm-provisioning.png)

---

### 5. Intégration du Nœud Maître Physique (Raspberry Pi) & Cloudflare Zero Trust (Sprint 2)
Interconnexion sécurisée entre le cluster Raspberry Pi local et le backend Cloud via **Cloudflare Tunnel** et **WARP** (contournement de l'isolation Wi-Fi et pare-feux).

| Tunnel Cloudflare & Réplique Active (ARM64) | Routage Public vers le Listener (`localhost:5000`) |
| :---: | :---: |
| ![Cloudflare Tunnel Overview](screenshots/tunnel.png) | ![Cloudflare Routes](screenshots/cloudflare%20routes.png) |

| Démon `cloudflared` & WARP Actifs sur Raspberry Pi | Mise à jour & Exécution des Scripts du Nœud Maître |
| :---: | :---: |
| ![Statut Cloudflared](screenshots/verifier%20cloudflare%20status%20healthy.jpeg) | ![Exécution Scripts Master Node](screenshots/executing%20scripts%20in%20master%20node.jpeg) |

---

### 6. Contrôle Hardware Réel & Rollback Automatique (Anti-OOM)
Vérification des limites physiques de la Raspberry Pi (`free -m`) avant allocation : en cas de demande excessive (ex: 4 Go demandés alors que seulement 3.25 Go sont disponibles), le déploiement est rejeté avec un message d'erreur explicite et les ressources sont immédiatement libérées.

![Gestion d'erreur et Rollback](screenshots/test-error%20deploiement.png)

---

### 7. Infrastructure Conteneurisée (Docker Desktop)
Les 5 services interconnectés et orchestrés via Docker Compose (Nginx, Backend, Frontend, PostgreSQL, Redis).

| Conteneurs en cours d'exécution | Images Docker construites |
| :---: | :---: |
| ![Conteneurs Docker](screenshots/docker-containers.png) | ![Images Docker](screenshots/docker-images.png) |

---

### 8. Dashboard Matériel Master Node & Télémétrie Physique (Sprint 3)
Supervision matérielle en temps réel accessible publiquement sur [`https://master.aslouneyahya.com/dashboard`](https://master.aslouneyahya.com/dashboard). Ce tableau de bord interroge directement les capteurs physiques du Raspberry Pi 4 (température SoC, charge système, mémoire vive, stockage NVMe/SD) et expose la consommation réelle calculée pour chaque machine virtuelle (CPU, RAM allouée vs utilisée, stockage).

![Dashboard Master Node Raspberry Pi](<screenshots/dashboard of the rasperry pi, with mater asloune yahy com link showing all metrics.png>)

---

### 9. Streaming des Journaux de Déploiement en Direct (AWS CloudWatch Style)
Console de streaming temps réel inspirée d'AWS CloudWatch. Chaque étape du cycle de vie (`VALIDATION`, `RESOURCE_ALLOCATION`, `STORAGE_INIT`, `CLOUD_INIT`, `NETWORK_SETUP`, `BOOT_COMPLETE`) est journalisée avec timestamp, niveau de sévérité (`INFO`, `WARN`, `ERROR`), filtrage dynamique, auto-scroll et option d'exportation au format `.log`.

![Logs de Déploiement en Direct](<screenshots/logs page in inpt cloud platform.png>)

---

### 10. Console Web SSH Interactive Intégrée
Terminal Web direct dans le navigateur émulant une véritable session SSH (`root@vm:~#`). Il permet aux utilisateurs et administrateurs d'exécuter des commandes système en direct, d'administrer leurs instances et d'interagir avec le système de fichiers sans nécessiter de client SSH tiers sur leur poste client.

![Console Web SSH](<screenshots/ssh interface in inpt cloud platform.png>)

---

### 11. Services Système & Connectivité Zero Trust sur Raspberry Pi (Sprint 3)
Maintien en conditions opérationnelles des services d'orchestration via les démons `systemd` (`inpt-master-node.service` et `cloudflared.service`), garantissant la haute disponibilité de l'API Edge et la connectivité Zero Trust avec Cloudflare sans ouverture de ports entrants.

| Démons Systemd Actifs sur Raspberry Pi | Statut Sain du Tunnel Cloudflare Zero Trust |
| :---: | :---: |
| ![Activation Services Systemd](<screenshots/activating inpt-maste-node  and  cloudflared serivices in rasperry pi.jpg>) | ![Tunnel Cloudflare Healthy](<screenshots/cloudflare  tunnel  healthy state  in dashboard.png>) |

---

### 12. Cluster Multi-Nœuds & Virtualisation Matérielle KVM sur Worker Dédié (Sprint 4)
Orchestration distribuée multi-nœuds avec séparation stricte entre le Master Node (contrôle, ordonnanceur *Least-Loaded*, API Edge) et le Worker Node (hyperviseur KVM matériel). Contournement de l'isolation Wi-Fi universitaire (*AP Client Isolation*) via un patron architectural d'**Outbound Tunnel Task Queue (Long-Polling)**.

| Dashboard Central & Télémétrie Instance Active | Preuve d'Exécution Matérielle KVM (`-enable-kvm`) sur Worker |
| :---: | :---: |
| ![Instance Active sur Worker](screenshots/sprint4/04-vm-active-worker-telemetry.png) | ![Exécution KVM sur Raspberry Pi Worker](screenshots/sprint4/08-worker-kvm-hardware-execution.jpeg) |

👉 **[Consulter le rapport complet et la galerie de preuves du Sprint 4 (8 captures décortiquées)](SPRINT4_README.md)** *(également disponible dans [screenshots/sprint4/README.md](screenshots/sprint4/README.md))*

---

### 13. Cluster 100% Décentralisé Peer-to-Peer (P2P) & Haute Disponibilité (Sprint 5)
Migration vers un démon universel identique (`cluster-node`) sur chaque Raspberry Pi 4 : élimination du point unique de défaillance (SPOF) grâce à des répliques `cloudflared`, synchronisation **Gossip** des tables de pairs, **Garbage Collector TTL (180s)**, file de tâches partagée avec Watchdog (18s) et basculement sans interruption en cas de panne matérielle d'un nœud. *(L'authentification sociale OAuth2 Google / GitHub et le durcissement Control Plane `US6.1`–`US6.4` constituent le Sprint 6 dans [BACKLOG.md](BACKLOG.md)).*

| Flotte P2P Complète (3 / 3 Nœuds Pairs Actifs) | Basculement Zéro Downtime après Arrêt de `node-pi-01` |
| :---: | :---: |
| ![Dashboard P2P 3 Nœuds en Ligne](<screenshots/sprint5/dashboard will all nodes online.png>) | ![Dashboard après arrêt de Node 1](<screenshots/sprint5/dashboard after stopping node 1.png>) |

👉 **[Consulter le rapport complet du Sprint 5 (Réalisations, Reste à faire, Problèmes, Choix techniques & Captures)](SPRINT5_README.md)** *(également disponible dans [screenshots/sprint5/README.md](screenshots/sprint5/README.md))*

---

### 14. Authentification Sociale OAuth2 / OIDC (Google & GitHub) & Liaison Explicite (Sprint 6)
Intégration de **Spring Security 6 OAuth2 Client** (`Google OIDC` & `GitHub OAuth2`) dans le Control Plane Spring Boot / React tout en préservant l'authentification locale **Argon2id + Bucket4j**. Politique anti-prise de contrôle de compte (aucune liaison silencieuse par email : liaison explicite après connexion locale via `POST /api/auth/link/{provider}`) et pont de session Redis 7 (`USER_ID`).

| Page de Connexion Unifiée (Argon2id + Google + GitHub) | Dashboard Authentifié & Fournisseurs Liés |
| :---: | :---: |
| ![Login Unifié OAuth2](<screenshots/sprint6/updated dashboard.png>) | ![Dashboard Authentifié Google](<screenshots/sprint6/auth successfully by google.png>) |

👉 **[Consulter le rapport complet du Sprint 6 (Architecture OAuth2, 5 captures décortiquées, Problèmes & Tests)](SPRINT6_README.md)** *(également disponible dans [screenshots/sprint6/README.md](screenshots/sprint6/README.md))*

---

## 🛠️ Stack Technique & Justification des Choix

* **Reverse Proxy & TLS — Nginx (Alpine) :** Choisi pour son empreinte mémoire minime (<15 Mo), son débit élevé et sa fiabilité pour gérer la terminaison TLS 1.3, le forçage HTTPS, le HSTS et les en-têtes CSP stricts.
* **Backend — Spring Boot 3.3 (Java 21) & Spring Security 6 (OAuth2 Client) :** Retenu pour sa robustesse d'entreprise, le support des Virtual Threads Java 21, l'isolation stricte des couches (Controller, Service, Repository) et l'intégration native d'OAuth2 / OIDC (**Google** & **GitHub**).
* **Nœuds Edge P2P (`cluster-node`) & Hyperviseur KVM — Raspberry Pi 4 (ARM64), FastAPI & QEMU/KVM :** Chaque Raspberry Pi 4 exécute un démon pair homogène (`cluster-node`) avec accélération matérielle `/dev/kvm` (`-enable-kvm -cpu host`), disques différentiels QCOW2 Copy-on-Write (`< 0.2s`), synchronisation Gossip entre répliques et interaction asynchrone native avec les scripts Bash/systemd Linux.
* **Connectivité Zero Trust — Cloudflare Tunnel (`cloudflared`) :** Élimine l'ouverture de ports entrants sur la box / pare-feu (aucun risque de scan de ports) et contourne l'isolation Wi-Fi universitaire grâce à un tunnel chiffré sortant sécurisé vers le domaine public.
* **Frontend — React 18 & Vite :** Vite procure un rechargement à chaud (HMR) instantané et des builds légers ; React 18 permet une interface réactive avec gestion fine des états en temps réel (streaming de logs, télémétrie matérielle, terminal Web SSH).
* **Base de Données — PostgreSQL 16 (Identifiants UUIDv7) :** SGBD relationnel garantissant la conformité ACID complète ; les UUIDv7 combinent un timestamp temporel et de l'aléa cryptographique, éliminant le risque d'énumération d'URL tout en préservant l'efficacité des index B-Tree.
* **Gestion des Sessions — Redis 7 :** Base clé-valeur in-memory ultra-rapide permettant des sessions distribuées découplées du cycle de vie du conteneur applicatif, avec révocation instantanée côté serveur (anti-rejeu).
* **Hachage Cryptographique — Argon2id :** Vainqueur officiel de la *Password Hashing Competition*, recommandé par l'ANSSI, le NIST et l'OWASP pour sa résistance maximale aux attaques par GPU, FPGA et canaux auxiliaires grâce à sa dureté mémoire et temporelle configurable.
* **Orchestration Locale — Docker Compose :** Standardise l'intégralité de la chaîne de services (Nginx, Backend, Frontend, Postgres, Redis) dans des conteneurs isolés et reproductibles sur n'importe quel environnement de développement.

---

## 🚀 Démarrage Rapide

### 1. Configurer les variables d'environnement (optionnel pour OAuth2)
```bash
cp .env.example .env
# Renseigner GOOGLE_CLIENT_ID / GOOGLE_CLIENT_SECRET et GITHUB_CLIENT_ID / GITHUB_CLIENT_SECRET
# (Sans ces variables, la connexion locale par email/mot de passe reste 100 % fonctionnelle)
```

### 2. Lancer l'infrastructure complète
```bash
docker compose up -d --build
```
Accéder à l'application : **`https://localhost`**

### 3. Identifiants de Démonstration (pré-remplis)

| Utilisateur | Email | Mot de passe | Statut |
| :--- | :--- | :--- | :--- |
| **Administrateur** | `admin@inpt.ac.ma` | `Admin1234!` | `ACTIVE` |
| **Étudiant (Demo)** | `demo@inpt.ac.ma` | `Admin1234!` | `ACTIVE` |

*(Pour réinitialiser les comptes de test : `docker compose run --rm -e SPRING_PROFILES_ACTIVE=seed backend`)*

### 4. Exécuter les suites de tests automatisés
```bash
# Tests Backend Spring Boot & OAuth2 (27 tests dans Docker)
docker run --rm -v "${PWD}/backend:/app" -w /app maven:3.9-eclipse-temurin-21 mvn test

# Tests Cluster P2P & Haute Disponibilité Python (19 tests)
python -m unittest discover -s tests -p "test_*.py" -v
```

---

## 📡 Endpoints API Principaux

| Méthode | Route | Description | Accès |
| :--- | :--- | :--- | :--- |
| `POST` | `/api/auth/register` | Création d'un compte utilisateur | Public |
| `POST` | `/api/auth/login` | Authentification & création de session | Public |
| `POST` | `/api/auth/logout` | Révocation immédiate de la session | Session |
| `GET` | `/api/auth/me` | Informations du profil connecté | Session |
| `GET` | `/api/auth/oauth/status` | Disponibilité Google/GitHub & fournisseurs liés | Public / Session |
| `GET` | `/api/auth/oauth2/authorization/{provider}` | Démarrage du flux OAuth2 (`google` / `github`) | Public |
| `POST` | `/api/auth/link/{provider}` | Initiation de liaison explicite d'un fournisseur | Session |
| `GET` | `/api/vms` | Liste des VMs de l'utilisateur | Session |
| `POST` | `/api/vms` | Déploiement d'une nouvelle VM | Session |
| `GET` | `/api/vms/{id}` | Détails d'une machine spécifique | Session |
| `POST` | `/api/vms/{id}/start` | Démarrage d'une VM arrêtée | Session |
| `POST` | `/api/vms/{id}/stop` | Arrêt d'une VM active | Session |
| `DELETE`| `/api/vms/{id}` | Destruction et nettoyage des ressources | Session |

---

## 🛡️ Sécurité & Résilience (OWASP & NIST)

* **Argon2id & Temps constant :** Protection contre les attaques temporelles et le cassage de mots de passe.
* **OAuth2/OIDC Anti-Account Takeover :** Vérification stricte de l'email (`email_verified` / `/user/emails` `primary+verified`), aucune liaison silencieuse par simple correspondance d'email (liaison explicite après connexion locale via `POST /api/auth/link/{provider}`), cookies `SameSite=Lax` et séparation des secrets hors dépôt.
* **UUIDv7 :** Identifiants temporels non séquentiels empêchant le scraping d'URL.
* **Rate Limiting (Bucket4j) :** Protection contre les attaques par force brute (5 tentatives / min / IP).
* **Isolation Multi-tenant :** Chaque utilisateur ne peut accéder qu'aux VMs dont il est propriétaire.
* **Rollback automatique :** En cas d'erreur de provisionnement ou saturation mémoire, libération immédiate des ressources et marquage `FAILED`.

---

## 🏗️ Cycle de Vie & Cartographie du Déploiement des VMs (Sprint 3)

### 1. Flux d'Exécution & Provisioning de Bout en Bout

```mermaid
sequenceDiagram
    autonumber
    actor User as Développeur / Utilisateur
    participant Front as Frontend (React / Vite)
    participant Nginx as Reverse Proxy (Nginx TLS)
    participant Back as Backend (Spring Boot 3)
    participant DB as PostgreSQL (authdb)
    participant Master as Master Node (FastAPI sur Pi)
    participant Engine as provision.sh (Hardware Pi 4)

    User->>Front: Formulaire création VM (Nom, OS, CPU, RAM, Clé SSH, Ports)
    Front->>Nginx: POST /api/vms
    Nginx->>Back: Proxy vers Spring Boot :8080
    Back->>DB: Sauvegarde entité VM (Statut: PROVISIONING, UUIDv7)
    Back->>DB: Écriture logs AWS-style (VALIDATION, RESOURCE_ALLOCATION)
    Back->>Master: POST https://master.aslouneyahya.com/vms (x-api-key)
    Master->>Engine: bash provision.sh --id ... --name ... --ram ...
    Note over Engine: 1. Contrôle RAM réelle (free -m)<br/>2. Allocation /var/lib/inpt-cloud/vms/{UUID}<br/>3. Attribution IP (192.168.60.x)<br/>4. Init conteneur/VM & pare-feu
    Engine-->>Master: JSON {status: SUCCESS, ip: "192.168.60.x"}
    Master-->>Back: Réponse VmOperationResponse
    Back->>DB: Mise à jour VM (Statut: RUNNING, IP, NodeId)
    Back->>DB: Logs (NETWORK_SETUP, DHCP_LEASE, BOOT_COMPLETE)
    Back-->>Front: Instance créée et active
    Front-->>User: Affichage carte VM, barres de consommation & Console SSH active
```

---

### 2. Cartographie des Fichiers du Système de Déploiement

| Couche | Fichier Source | Rôle Système & Responsabilité |
| :--- | :--- | :--- |
| **1. UI Formulaire** | `frontend/src/components/VmManager.jsx` | Modal de création, validation côté client et affichage des jauges télémétriques temps réel. |
| **2. API Frontend** | `frontend/src/api/vms.js` | Requêtes Axios (`POST /api/vms`, `POST /exec`, `/logs`, `/start`, `/stop`). |
| **3. Proxy & Sécurité** | `nginx/nginx.conf` | Terminaison TLS 1.3, CSP, proxy vers backend et WebSocket upgrade. |
| **4. Contrôleur REST** | `backend/src/main/java/ma/inpt/cloud/vm/VmController.java` | Endpoints sécurisés, validation `@Valid`, gestion des quotas utilisateurs. |
| **5. Orchestrateur Métier** | `backend/src/main/java/ma/inpt/cloud/vm/service/VmService.java` | Génération UUID v7, journalisation AWS CloudWatch (`VmLog`), dispatching au cluster physique. |
| **6. Client Master Node** | `backend/src/main/java/ma/inpt/cloud/vm/client/MasterNodeClient.java` | Client HTTP Spring `RestClient` communiquant avec le Raspberry Pi via Cloudflare Tunnel. |
| **7. Listener API Edge** | `master-node/app/main.py` | API FastAPI sur le Pi recevant les ordres de provisioning, power et exécution Web SSH. |
| **8. Moteur Hardware** | `master-node/scripts/provision.sh` | **Moteur d'orchestration sur le Raspberry Pi** : contrôle des sondes mémoire réelles (`free -m`), création de `/var/lib/inpt-cloud/vms/<ID>/vm.conf`, isolation et pare-feu. |
| **9. Console Web SSH** | `master-node/scripts/exec.sh` | Moteur d'exécution bash directe pour les commandes Web SSH dans le conteneur/hôte. |
| **10. Dashboard Nœud** | `master-node/app/dashboard.py` | Générateur du Dashboard matériel Master Node (`https://master.aslouneyahya.com/dashboard`). |
| **11. Persistance DB** | `backend/src/main/java/ma/inpt/cloud/vm/VirtualMachine.java` | Entité JPA stockant l'état de l'instance, IP, ports, et association utilisateur. |

---

### 3. Emplacement Physique & Commandes d'Accès sur le Raspberry Pi

Sur le Raspberry Pi hôte, chaque instance virtuelle réside dans le système de fichiers local :

```text
/var/lib/inpt-cloud/vms/<VM_UUID>/
└── vm.conf    # Métadonnées : NAME, OS, CPU, RAM_MB, DISK_GB, IP, STATUS
```

#### Accès et administration directe en terminal sur le Pi :
```bash
# 1. Accès direct en SSH à une VM
ssh root@192.168.60.204

# 2. Exécuter une commande dans la VM via l'outil d'exécution local
cd ~/cloud-platform-inpt/master-node/scripts
./exec.sh --id <VM_UUID> --cmd "uname -a"

# 3. Inspecter la configuration de toutes les VMs déployées
cat /var/lib/inpt-cloud/vms/*/vm.conf

# 4. Démarrer ou éteindre une instance manuellement
./power.sh --id <VM_UUID> --action stop
./power.sh --id <VM_UUID> --action start
```

