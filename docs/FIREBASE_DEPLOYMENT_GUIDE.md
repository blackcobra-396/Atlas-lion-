# ATLAS LION — Guide de Déploiement Firebase & Sécurité Production (Stage 3.1)

Ce guide détaille l'ensemble des étapes nécessaires pour connecter le projet **ATLAS LION** à une infrastructure Google Cloud / Firebase réelle, sécurisée et conforme aux règles *Zero-Trust*.

---

## 1. Création du Projet Firebase (Console)

1. Rendez-vous sur la [Console Firebase](https://console.firebase.google.com/).
2. Cliquez sur **Ajouter un projet** et nommez-le (ex: `atlas-lion-streaming`).
3. Activez ou désactivez Google Analytics selon vos besoins et validez la création.
4. Dans le menu de gauche :
   - Rendez-vous dans **Authentication** > Onglet **Sign-in method** :
     - Activez **Email/Password** ou **Google Sign-In** selon vos flux abonnés.
   - Rendez-vous dans **Firestore Database** :
     - Cliquez sur **Créer une base de données**.
     - Choisissez le mode de production et sélectionnez la région la plus proche de vos utilisateurs (ex: `europe-west1` ou `europe-west2`).
   - Rendez-vous dans **Storage** :
     - Cliquez sur **Commencer** et confirmez l'emplacement du bucket.

---

## 2. Configuration Android (`google-services.json`)

1. Dans les paramètres du projet Firebase (**Paramètres du projet** > Général) :
   - Cliquez sur **Ajouter une application** > icône **Android**.
   - **Nom du package Android :** `com.aistudio.atlaslion.app` (doit correspondre à `applicationId` dans `app/build.gradle.kts`).
   - **Empreinte de certificat SHA-1 :** (Requis pour Google Sign-In). Obtenez l'empreinte avec :
     ```bash
     keytool -list -v -keystore ./debug.keystore -alias androiddebugkey -storepass android -keypass android
     ```
2. Téléchargez le fichier `google-services.json`.
3. Déposez-le impérativement dans le répertoire du module Android :
   ```
   /app/google-services.json
   ```
4. Le plugin Google Services est déjà configuré dans `app/build.gradle.kts` :
   ```kotlin
   alias(libs.plugins.google.services)
   ```

---

## 3. Configuration Web (`.env`)

1. Dans la Console Firebase, ajoutez une application **Web** :
   - Donnez-lui un nom (ex: `atlas-lion-web`).
   - Copiez l'objet de configuration `firebaseConfig`.
2. Créez un fichier `/web/.env` (ou remplissez les variables d'environnement dans votre plateforme de déploiement) basé sur `/web/.env.example` :
   ```bash
   VITE_FIREBASE_API_KEY="AIzaSy..."
   VITE_FIREBASE_AUTH_DOMAIN="atlas-lion-streaming.firebaseapp.com"
   VITE_FIREBASE_PROJECT_ID="atlas-lion-streaming"
   VITE_FIREBASE_STORAGE_BUCKET="atlas-lion-streaming.appspot.com"
   VITE_FIREBASE_MESSAGING_SENDER_ID="123456789012"
   VITE_FIREBASE_APP_ID="1:123456789012:web:abcdef"
   VITE_ENABLE_DEV_MOCK_AUTH="false"
   ```

---

## 4. Déploiement des Règles Firestore & Index Composites

Installez et connectez la CLI Firebase sur votre machine locale :
```bash
npm install -g firebase-tools
firebase login
firebase use --add atlas-lion-streaming
```

Déployez les règles de sécurité Firestore auditées et les index composites :
```bash
# Déploiement des règles et des index Firestore uniquement
firebase deploy --only firestore
```

- **Règles (`firestore.rules`) :** Bloquent toute auto-élévation de privilèges, interdisent aux abonnés de créer un compte avec statut `ACTIVE` ou package payant, isolent les fournisseurs IPTV et garantissent l'immutabilité des logs.
- **Index (`firestore.indexes.json`) :** Créent les index composites sur `subscriptions`, `channels`, `movies`, `series` et `activity_logs`.

---

## 5. Déploiement des Règles Firebase Storage

Déployez les règles de sécurité du stockage multimédia :
```bash
firebase deploy --only storage
```
- **Règles (`storage.rules`) :** Autorisation de lecture publique pour le catalogue média et les logos de chaînes, restriction d'écriture aux seuls administrateurs authentifiés, avec validation stricte du type MIME (images JPEG/PNG/WebP/SVG, vidéos MP4/WebM) et limitation de taille à 5 Mo pour les visuels.

---

## 6. Déploiement des Cloud Functions

Les opérations sensibles sur les abonnements (création d'abonné avec calcul de date, suspension, prolongation, réattribution de forfait) sont isolées côté serveur dans le dossier `/functions`.

1. Installez les dépendances du dossier `functions` :
   ```bash
   cd functions
   npm install
   ```
2. Compilez et déployez les Cloud Functions :
   ```bash
   npm run build
   firebase deploy --only functions
   ```
3. Fonctions déployées :
   - `createSubscriberSecure` : Inscription sécurisée, calcul de date d'échéance, attribution du forfait et journalisation d'audit.
   - `toggleSubscriberStatusSecure` : Suspension / réactivation de compte avec enregistrement de la raison.
   - `extendSubscriptionSecure` : Calcul d'extension de date strict UTC côté serveur.
   - `assignPackageSecure` : Modification de palier et recalcul de la limite d'écrans simultanés.
   - `validateSubscriberAccessSecure` : Vérification pré-lecture (état actif, date non expirée, quota d'écrans respecté).

---

## 7. Initialisation du Super Administrateur

Une fois Firestore déployé, créez manuellement ou via la CLI votre premier Super Administrateur dans la collection `admins` :
- **Chemin du document :** `/admins/<AUTH_UID_DE_L_ADMIN>`
- **Champs requis :**
  ```json
  {
    "id": "<AUTH_UID>",
    "email": "superadmin@atlaslion.tv",
    "displayName": "Directeur Technique",
    "role": "SUPER_ADMIN",
    "status": "ACTIVE",
    "createdAt": "2026-10-30T12:00:00Z",
    "updatedAt": "2026-10-30T12:00:00Z"
  }
  ```
Toutes les règles Firestore (`isActiveAdmin()`, `isSuperAdmin()`) vérifieront immédiatement l'existence de ce document associé à l'UID d'authentification Firebase.
