# ⌚ Je suis ici — Wear OS

Version montre (Galaxy Watch 4 et plus récentes, Wear OS 3+) de **Je suis ici** :
la montre relève ta position GPS, affiche une petite carte satellite, et l'envoie
d'un appui à l'appli **Je suis ici** du téléphone, qui propose aussitôt de la
partager par WhatsApp, Telegram, Gmail…

<p align="center">
  <img src="docs/montre.png" width="260" alt="Je suis ici sur Galaxy Watch">
  &nbsp;&nbsp;
  <img src="docs/telephone.jpg" width="260" alt="Position reçue sur le téléphone">
</p>
<p align="center"><sub>Sur la montre (carte floutée) → reçue sur le téléphone, prête à partager (position de démonstration, ⌚ dans le bandeau)</sub></p>

## Télécharger

- Montre : https://github.com/fredfokan/je-suis-ici-wear/releases/latest/download/je-suis-ici-wear.apk
- Téléphone (v2.1 ou plus, obligatoire pour l'envoi) : https://github.com/fredfokan/je-suis-ici-app/releases/latest/download/je-suis-ici.apk

## Installer sur la montre

1. Sur la montre : *Paramètres → À propos de la montre → Informations sur le logiciel*, toucher 7× *Version du logiciel*,
   puis *Options de développeur* → activer **Débogage ADB** et **Débogage sans fil**.
2. Sur le téléphone, installer **Wear Installer 2** (Play Store), l'associer à la montre
   (*Débogage sans fil → Associer un nouvel appareil* : IP, port, code).
3. Choisir `je-suis-ici-wear.apk` et l'installer. Ouvrir l'appli sur la montre et autoriser la position.

## Fonctionnement

- La montre et le téléphone communiquent par la *Wearable Data Layer* de Google : les deux applis
  doivent porter le même nom de paquet (`ch.fokan.jesuisici`) **et la même signature** — installe
  donc les APK publiés ici, pas une version recompilée.
- Message `/jesuisici/spot` (`lat;lon;précision;heure`) → le téléphone affiche une notification
  « Position reçue de la montre » → l'appli s'ouvre sur cette position, capture prête à partager.
- Aucune donnée collectée, aucun serveur : seules les tuiles satellite (Esri World Imagery) sont téléchargées.

## Compiler

Kotlin, Jetpack Compose for Wear OS. `./gradlew assembleRelease` (signature lue depuis le fichier
indiqué par `JESUISICI_KEYS`, hors dépôt).
