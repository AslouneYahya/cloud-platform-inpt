# INPT Cloud Platform — Sprint 6 : Captures & Preuves OAuth2 / OIDC (Google & GitHub)

> **Projet d'Innovation — Institut National des Postes et Télécommunications (INPT, Rabat)**  
> **Étudiant :** Yahya ASLOUNE | **Encadrantes :** Pr. Safae DAHMANI & Pr. Kaouthar BOUSSELAM  
> **Rapport complet :** Voir [`SPRINT6_README.md`](../../SPRINT6_README.md)

---

## 📸 Galerie de Preuves End-to-End sur `https://localhost`

Les 5 captures ci-dessous montrent la connexion unifiée (Argon2id + OAuth2), les écrans de consentement réels Google et GitHub ainsi que les tableaux de bord authentifiés avec gestion des fournisseurs liés.

---

### Capture 1 : Page de Connexion Unifiée (`LoginPage.jsx`)

![Page de connexion unifiée avec Google et GitHub](<updated dashboard.png>)

* **Fichier :** [`updated dashboard.png`](<updated dashboard.png>)
* Formulaire local conservé (`Email address`, `Password`, `Sign in`) accompagné des boutons **`Continue with Google`** et **`Continue with GitHub`**.

---

### Capture 2 : Consentement Google OIDC (`cloud inpt`)

![Consentement Google OAuth2](<google auth.png>)

* **Fichier :** [`google auth.png`](<google auth.png>)
* Écran de consentement Google autorisant l'accès au profil et à l'adresse e-mail vérifiée (`yeah02964@gmail.com`).

---

### Capture 3 : Dashboard Authentifié via Google Sign-In

![Dashboard authentifié via Google](<auth successfully by google.png>)

* **Fichier :** [`auth successfully by google.png`](<auth successfully by google.png>)
* Connexion réussie (`Signed in successfully with your external provider.`), statut **`ACTIVE`**, fournisseur **`Google : Linked`** et option **`Link GitHub`**.

---

### Capture 4 : Autorisation GitHub OAuth2 (`cloud inpt`)

![Autorisation GitHub OAuth2](<github auth.png>)

* **Fichier :** [`github auth.png`](<github auth.png>)
* Écran d'autorisation GitHub pour l'application **`cloud inpt`** (`Email addresses (read-only), profile information (read-only)`).

---

### Capture 5 : Dashboard Authentifié via GitHub Sign-In

![Dashboard authentifié via GitHub](<github auth successfully.png>)

* **Fichier :** [`github auth successfully.png`](<github auth successfully.png>)
* Connexion réussie via l'adresse e-mail principale vérifiée GitHub (`aslouneyahya@gmail.com`), statut **`ACTIVE`**, fournisseur **`GitHub : Linked`** et option **`Link Google`**.
