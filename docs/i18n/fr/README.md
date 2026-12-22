---
layout: default
title: French
parent: Locale
---

[Anglais](https://github.com/SasanLabs/VulnerableApp/blob/master/docs/index.md) | [Русский](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/ru/README.md) | [Chinois (simplifié)](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/zh-CN/README.md) | [Hindi](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/hi/README.md) | [Pendjabi](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/pu/README.md) | [Coréen](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/ko/README.md) | [Portugais (Brésil)](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/pt-BR/README.md) | [Français](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/fr/README.md) | [Indonésien](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/id/README.md)

# ![OWASP VulnerableApp](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/logos/Coloured/iconColoured.png) OWASP VulnerableApp

![OWASP Incubator](https://img.shields.io/badge/owasp-incubator-blue.svg) ![](https://img.shields.io/github/v/release/SasanLabs/VulnerableApp?style=flat) [![Licence](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0) ![Java CI avec Gradle](https://github.com/SasanLabs/VulnerableApp/workflows/Java%20CI%20with%20Gradle/badge.svg) [![PRs welcome](https://img.shields.io/badge/PRs-welcome-brightgreen.svg?style=flat-square)](http://makeapullrequest.com) [![Docker Pulls](https://badgen.net/docker/pulls/sasanlabs/owasp-vulnerableapp?icon=docker&label=pulls)](https://hub.docker.com/r/sasanlabs/owasp-vulnerableapp/) [![codecov](https://codecov.io/gh/SasanLabs/VulnerableApp/graph/badge.svg?token=DTS3PA8WXZ)](https://codecov.io/gh/SasanLabs/VulnerableApp)

## Cassez-le. Scannez-le. Reproduisez-le. Évaluez-vous par rapport à lui. Améliorez-le.

OWASP VulnerableApp est une application modulaire délibérément vulnérable, conçue principalement pour valider et évaluer les scanners de sécurité au moyen de scénarios de test reproductibles, tout en soutenant l'apprentissage et l'expérimentation.

### 🔍 Ce qui le différencie
Contrairement aux applications vulnérables traditionnelles, VulnerableApp est conçu comme un écosystème de sécurité testable, et non comme une application d'entraînement statique.

### Il permet :

- 🔬 l'évaluation comparative (benchmarking) de scanners tels que Burp Suite, OWASP ZAP et des moteurs DAST personnalisés
- 🧩 une conception modulaire des vulnérabilités permettant de nouveaux scénarios sans modifier les services centraux
- 📊 les tests de régression de sécurité entre les versions et les environnements
- 🎯 une simulation réaliste de la surface d'attaque pour les modèles modernes d'applications web
- 🧪 un comportement déterministe des vulnérabilités permettant des résultats de scan répétables
- 🧠 un outil conçu pour les ingénieurs en sécurité, les chercheurs et les enseignants

![Pile d'architecture complète](../../logos/Sasanlabs/french.png)


### VulnerableApp vous aide à :

- valider le comportement des outils de sécurité face à des schémas de vulnérabilités connus
- construire des environnements contrôlés pour l'expérimentation en matière de sécurité
- étendre la couverture des vulnérabilités à mesure que de nouvelles techniques d'attaque émergent
- exécuter des chaînes de tests de sécurité cohérentes et répétables

### ⚙️ Pourquoi c'est important

La plupart des applications vulnérables sont :
- statiques
- difficiles à étendre
- conçues uniquement pour l'apprentissage manuel

### VulnerableApp est construit pour :
l'automatisation, la reproductibilité et l'évolution

## Interface utilisateur
#### Mode Challenge
![Challenge Mode](../../gifs/challenge-mode.gif)

#### Changer de mode (Challenge & Scanner)
![Switching Modes](../../gifs/scanner-mode.gif)

#### Points de terminaison du mode Scanner (DAST & SAST)
![Scanner Mode](../../gifs/scanner-mode1.gif)

#### Comparateur de benchmark du mode Scanner
![Scanner Benchmark](../../gifs/scanner-benchmark.gif)

### Exécuter le projet
Il existe 2 façons d'exécuter le projet :
1. Le moyen le plus simple d'exécuter le projet consiste à utiliser des conteneurs Docker qui lancent la VulnerableApplication complète avec tous ses composants. Pour exécuter l'application en mode Docker, suivez les étapes suivantes :
    1. Téléchargez et installez [Docker Compose](https://docs.docker.com/compose/install/) 
    2. Clonez ce dépôt GitHub
    3. Ouvrez le terminal et accédez au répertoire racine du projet
    4. Exécutez la commande ```docker-compose pull && docker-compose up```
    5. Ouvrez votre navigateur et accédez à `http://localhost` : vous obtiendrez l'interface utilisateur de VulnerableApp.
    6. Mailpit est également disponible à l'adresse `http://localhost/mailpit/` pour consulter les e-mails capturés par le serveur SMTP local.
    
    **Remarque** : les étapes ci-dessus exécutent la dernière version non publiée de VulnerableApp. Si vous souhaitez exécuter la dernière version publiée, utilisez le tag Docker **latest**.
2. Une autre façon d'exécuter VulnerableApp en tant qu'application vulnérable autonome consiste à :
    1. Accéder à la [section Releases](https://github.com/SasanLabs/VulnerableApp/releases) sur GitHub et télécharger le Jar de la dernière version publiée
    2. Déplacer le JAR téléchargé dans le répertoire racine du projet, puis ouvrir le terminal dans ce répertoire
    3. Exécuter la commande ```java -jar VulnerableApp-*```
    4. Ouvrir votre navigateur et accéder à `http://localhost:9090/VulnerableApp`. Vous obtiendrez l'interface utilisateur héritée (Legacy UI) de VulnerableApp.

## Construire le projet
Il existe 2 façons de construire et d'utiliser ce projet :
1. Comme une application Docker, qui permettra d'exécuter la VulnerableApplication complète. Pour exécuter l'application en mode Docker, suivez les étapes suivantes :
    1. Construisez l'image Docker en exécutant `./gradlew jibDockerBuild` (tag `sasanlabs/owasp-vulnerableapp:unreleased`)
    2. Exécutez `docker-compose -f docker-compose.local.yml up` dans le répertoire racine du projet
    3. Ouvrez votre navigateur et accédez à `http://localhost` : vous obtiendrez l'interface utilisateur de VulnerableApp.

    **Remarque** : `docker-compose.local.yml` ne définit pas les services JSP ni PHP, qui ne peuvent donc pas être testés avec cette pile.
2. Comme une application Spring Boot, qui fonctionnera avec l'interface héritée (Legacy UI) ou l'API REST, mais offre l'avantage de pouvoir déboguer et résoudre les problèmes. C'est le moyen le plus simple :
    1. Importez le projet dans votre IDE préféré et exécutez-le
    2. Ouvrez votre navigateur et accédez à : `http://localhost:9090/VulnerableApp` pour utiliser l'interface héritée (Legacy UI) de VulnerableApp afin de déboguer et de tester.

## Contribuer au projet

Il existe plusieurs façons de contribuer au projet :
1. Si vous êtes développeur et que vous débutez dans le projet, commencez par parcourir la liste des [issues](https://github.com/SasanLabs/VulnerableApp/issues) portant la mention `good first issue`, qui constitue un bon point de départ.
2. Si vous êtes développeur ou professionnel de la sécurité et que vous souhaitez ajouter un nouveau type de vulnérabilité, vous pouvez générer la vulnérabilité d'exemple en exécutant `./gradlew GenerateSampleVulnerability`. Cette commande génère le modèle de la vulnérabilité d'exemple, avec des espaces réservés (placeholders) et des commentaires. Les fichiers modifiés peuvent être consultés dans les journaux de la commande ou dans l'historique GitHub. Vous pouvez accéder à ces fichiers, remplir les espaces réservés, puis construire le projet pour voir l'effet produit.
3. Si vous souhaitez contribuer au projet en le faisant connaître ou en participant à sa croissance, n'hésitez pas à partager vos idées dans la section des discussions ou dans les issues, et nous en discuterons ensemble.

## Tester avec l'UI moderne
VulnerableApp-facade fournit une UI moderne pour VulnerableApp. Pour tester vos modifications locales avec l'UI moderne :

1. **Prérequis** : assurez-vous que Docker et Docker-Compose sont installés.
2. **Exécutez le script de test** :
   - Sous Windows : `.\scripts\testWithModernUI.bat`
   - Sous Linux/Mac : `./scripts/testWithModernUI.sh`

Ce script construit vos modifications locales sous la forme d'une image Docker (`sasanlabs/owasp-vulnerableapp:unreleased`) et démarre la pile locale (base app, facade et Mailpit) à l'aide de `docker-compose.local.yml`. Ce fichier ne définit pas les services JSP ni PHP, qui ne peuvent donc pas être testés avec cette pile.

3. **Accédez à l'UI** : ouvrez votre navigateur et accédez à `http://localhost` pour voir l'UI moderne avec vos modifications.

4. **Accédez à Mailpit** : ouvrez votre navigateur et accédez à `http://localhost/mailpit/` pour consulter les e-mails capturés par le serveur SMTP local.

## Technologies utilisées
- Java17
- Spring Boot
- ReactJS
- Javascript/TypeScript
 
### Se connecter à la base de données H2 intégrée
Pour accéder à la base de données depuis votre navigateur, visitez : `http://localhost:9090/VulnerableApp/h2`

Propriétés de connexion à la base de données :
```properties
JDBC Url: jdbc:h2:mem:testdb
User Name: admin
Password: hacker
```

## Types de vulnérabilités actuellement pris en charge

1. [Vulnérabilité JWT](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/jwt/)
2. [Injection de commande](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/commandInjection)
3. [Échecs cryptographiques](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cryptographicFailures)
4. [Vulnérabilité liée au téléversement de fichiers](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/fileupload)
5. [Vulnérabilité de traversée de chemin (Path Traversal)](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/pathTraversal)
6. [Injection SQL](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection)
    1. [SQLi basée sur les erreurs](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/ErrorBasedSQLInjectionVulnerability.java)
    2. [SQLi basée sur l'union](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/UnionBasedSQLInjectionVulnerability.java)
    3. [SQLi aveugle (Blind SQLi)](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/BlindSQLInjectionVulnerability.java)
7. [XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss)
    1. [XSS persistante](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/persistent)
    2. [XSS réfléchie](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/reflected)
8. [XXE](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xxe)
9. [Redirection ouverte](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect)
    1. [Basée sur le code de statut HTTP 3xx](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect/Http3xxStatusCodeBasedInjection.java)
10. [SSRF](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ssrf)
11. [IDOR](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/idor)
12. [Clickjacking](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/clickjacking)
13. [Injection LDAP](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ldapInjection)
14. [Vulnérabilité d'authentification](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/authentication)
15. [Vulnérabilité de réinitialisation de mot de passe](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/passwordReset)
16. [Désérialisation non sécurisée](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/deserialization)
17. [Gestion de session](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sessionManagement)
18. [Vulnérabilité basée sur les OTP](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/otp)
19. [Empoisonnement de cache](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cachePoisoning)

> **Vous débutez en sécurité ?** Pour découvrir ce que sont ces vulnérabilités, consultez la
> [liste des vulnérabilités OWASP](https://community.owasp.org/vulnerabilities/)
> et les [listes CWE Top N](https://cwe.mitre.org/scoring/index.html#top_n_lists).

## Évaluer votre scanner

VulnerableApp fournit un comparateur qui évalue les résultats d'un scanner par rapport à la vérité terrain intégrée au projet et génère un rapport de couverture / résultats manqués / résultats non appariés.
Les scanners DAST et SAST sont pris en charge via le même point de terminaison :

![Scanner Benchmark](../../gifs/scanner-benchmark.gif)

- Point de terminaison : `POST http://<baseurl>/VulnerableApp/scanner/benchmark`
- Corps de la requête — choisissez le format correspondant à votre scanner :
  - DAST : `{ tool, scanType: "DAST", findings: [ { url, type, cwe, wascId } ] }` (`scanType` est optionnel et vaut `DAST` par défaut ; `type`/`cwe`/`wascId` sont chacun optionnels — la correspondance sur un seul axe suffit)
  - SAST : `{ tool, scanType: "SAST", findings: [ { filePath, line, cwe, type } ] }`
- Corps de la réponse et fichier `benchmarks/<tool>-results.json` sur le disque : rapport de couverture
- Vérité terrain : `GET http://<baseurl>/VulnerableApp/scanner/dast` pour DAST et `GET http://<baseurl>/VulnerableApp/scanner/sast` pour SAST. Le chemin `/scanner` nu est déprécié et restera disponible jusqu'au 30 septembre 2027.

L'exécution du scanner lui-même est hors de portée — c'est à vous de fournir le JSON. Voir
[`benchmarks/README.md`](https://github.com/SasanLabs/VulnerableApp/blob/master/benchmarks/README.md) pour les schémas complets d'entrée/sortie,
les règles de correspondance, le vocabulaire canonique des types de vulnérabilités et des
exemples `curl`.

## Contact
Si vous êtes bloqué à l'une des étapes ou si vous ne comprenez pas quelque chose lié au projet et à ses objectifs, envoyez un e-mail à karan.sasan@owasp.org ou ouvrez une [issue](https://github.com/SasanLabs/VulnerableApp/issues), et nous ferons de notre mieux pour vous aider.

## Documentation et références

1. [OWASP Spotlight series overview of project](https://m.youtube.com/watch?v=hoCxzQQugZc&list=PLUKo5k_oSrfOTl27gUmk2o-NBKvkTGw0T&pp=iAQB)
2. [Overview video for OWASP Spotlight series](https://www.youtube.com/watch?v=HRRTrnRgMjs)
3. [Documentation](https://sasanlabs.github.io/VulnerableApp)
4. [Design Documentation](https://sasanlabs.github.io/VulnerableApp/DesignDocumentation.html)
5. [Owasp VulnerableApp](https://owasp.org/www-project-vulnerableapp/)
6. [Overview Video](https://www.youtube.com/watch?v=AjL4B-WwrrA&ab_channel=OwaspVulnerableApp)

### Blogs
1. [Overview of Owasp-VulnerableApp - Medium article](https://hussaina-begum.medium.com/an-extensible-vulnerable-application-for-testing-the-vulnerability-scanning-tools-cc98f0d94dbc)
2. [Overview of Owasp-VulnerableApp - Blogspot post](https://hussaina-begum.blogspot.com/2020/10/an-extensible-vulnerable-application.html)
3. [Introduction to Owasp VulnerableApp by Kenji Nakajima](https://jpn.nec.com/cybersecurity/blog/220520/index.html)
4. [Gen AI based platform Shannon exploiting VulnerableApp](https://qiita.com/fiord/items/9351bcff6d646862f181)
5. [I Built the OWASP ZAP File Upload Addon. Here’s Why VulnerableApp-Facade Had to Exist First](https://medium.com/p/52c4f2226ed3)

### Utilisation d'OWASP VulnerableApp
1. [View Global Academic Interest](../../Usage.md)
   
### Références de dépannage
1. [Reddit exploiting SQL Injection Vulnerability](https://www.reddit.com/r/hacking/comments/11wtf17/owasp_vulnerableappfacade_sql_injection/)
