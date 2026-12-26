---
layout: default
title: Telugu
parent: Locale
---

[English](https://github.com/SasanLabs/VulnerableApp/blob/master/docs/index.md) | [తెలుగు](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/te/README.md) | [Bahasa Indonesia](https://github.com/SasanLabs/VulnerableApp/tree/master/docs/i18n/id/README.md)

# ![OWASP VulnerableApp](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/logos/Coloured/iconColoured.png) OWASP VulnerableApp

## దీన్ని విచ్ఛిన్నం చేయండి. స్కాన్ చేయండి. ఫలితాలను పునరుత్పత్తి చేయండి. బెంచ్‌మార్క్ చేయండి. మెరుగుపరచండి.

OWASP VulnerableApp అనేది భద్రతా స్కానర్‌లను పరీక్షించడానికి మరియు వాటి పనితీరును అంచనా వేయడానికి రూపొందించిన ఒక మాడ్యులర్, ఉద్దేశపూర్వకంగా భద్రతా లోపాలు కలిగిన అప్లికేషన్. ఇది పునరావృతం చేయగల పరీక్షా సందర్భాల ద్వారా భద్రతా సాధనాలను నేర్చుకోవడానికి మరియు ప్రయోగాలు చేయడానికి కూడా ఉపయోగపడుతుంది.

### 🔍 దీని ప్రత్యేకత ఏమిటి?

సాధారణంగా ఉండే Vulnerable Applications లాగా కాకుండా, VulnerableApp అనేది కేవలం శిక్షణ కోసం రూపొందించిన స్థిరమైన అప్లికేషన్ కాదు. ఇది పరీక్షలు నిర్వహించడానికి వీలైన ఒక భద్రతా వ్యవస్థ.

### ఇది అందించే ముఖ్యమైన సదుపాయాలు:

- 🔬 Burp Suite, OWASP ZAP మరియు ఇతర custom DAST tools వంటి భద్రతా స్కానర్‌ల పనితీరును అంచనా వేయడం
- 🧩 Core services లో మార్పులు చేయకుండానే కొత్త vulnerability scenarios జోడించగలిగే మాడ్యులర్ డిజైన్
- 📊 వివిధ releases మరియు environments మధ్య security regression testing
- 🎯 ఆధునిక web application నమూనాల కోసం వాస్తవిక attack surface simulation
- 🧪 ఒకే విధమైన scanning results పొందడానికి స్థిరమైన vulnerability behavior
- 🧠 Security engineers, researchers మరియు educators కోసం రూపొందించబడింది

![Entire architecture stack](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/logos/Sasanlabs/english.png)

### VulnerableApp మీకు సహాయపడేవి:

- తెలిసిన vulnerability patterns ఆధారంగా security tools ఎలా పనిచేస్తాయో పరీక్షించడం
- Security experimentation కోసం నియంత్రిత environments రూపొందించడం
- కొత్త attack techniques వచ్చినప్పుడు vulnerability coverage విస్తరించడం
- స్థిరమైన మరియు పునరావృతం చేయగల security testing pipelines అమలు చేయడం

### ⚙️ ఇది ఎందుకు ముఖ్యం?

చాలా vulnerable applications:

- స్థిరమైన నిర్మాణాన్ని కలిగి ఉంటాయి
- విస్తరించడం కష్టంగా ఉంటుంది
- కేవలం manual learning కోసమే రూపొందించబడతాయి

### VulnerableApp ప్రత్యేకంగా రూపొందించబడింది:

Automation, reproducibility మరియు నిరంతర అభివృద్ధి కోసం.

## వినియోగదారు ఇంటర్‌ఫేస్ (User Interface)

#### Challenge Mode (సవాలు మోడ్)

![Challenge Mode](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/gifs/challenge-mode.gif)

#### మోడ్‌లను మార్చడం (Challenge & Scanner)

![Switching Modes](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/gifs/scanner-mode.gif)

#### Scanner Mode Endpoints (DAST & SAST)

![Scanner Mode](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/gifs/scanner-mode1.gif)

#### Scanner Mode Benchmark Comparator

![Scanner Benchmark](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/gifs/scanner-benchmark.gif)

### ప్రాజెక్ట్‌ను ఎలా రన్ చేయాలి (Running the project)

> **భద్రతా హెచ్చరిక:** VulnerableApp ఉద్దేశపూర్వకంగా భద్రతా లోపాలు కలిగిన అప్లికేషన్. దీన్ని ఎప్పుడూ పబ్లిక్ ఇంటర్నెట్‌కు అందుబాటులో ఉంచవద్దు. స్థానిక మరియు నియంత్రిత పరీక్షా వాతావరణంలో మాత్రమే ఉపయోగించండి. మరిన్ని వివరాలకు [Security Policy](https://github.com/SasanLabs/VulnerableApp/security/policy) చూడండి.

ఈ ప్రాజెక్ట్‌ను రన్ చేయడానికి రెండు మార్గాలు ఉన్నాయి:

**1. Docker ఉపయోగించి రన్ చేయడం**

Docker containers ఉపయోగించడం అత్యంత సులభమైన మార్గం. దీని ద్వారా VulnerableApp application మరియు దానికి అవసరమైన services ను రన్ చేయవచ్చు.

Docker application గా రన్ చేయడానికి ఈ దశలను అనుసరించండి:

1. [Docker Compose](https://docs.docker.com/compose/install/) ను Download చేసి Install చేయండి.
2. ఈ GitHub repository ని Clone చేయండి.
3. Terminal తెరిచి Project root directory కి వెళ్లండి.
4. ఈ command రన్ చేయండి:

   ```bash
   docker-compose pull && docker-compose up
   ```

5. Browser తెరిచి `http://localhost` ను సందర్శించండి. అక్కడ VulnerableApp User Interface కనిపిస్తుంది.
6. Local SMTP server ద్వారా అందుకున్న emails చూడటానికి Mailpit కూడా `http://localhost/mailpit/` వద్ద అందుబాటులో ఉంటుంది.

**గమనిక:** పై `docker-compose pull` command Docker Hub నుండి `latest` image ను Download చేస్తుంది. ఇది స్థానికంగా Build చేసిన `unreleased` image ను ఉపయోగించదు.

**2. Standalone VulnerableApp గా రన్ చేయడం**

1. GitHub లోని [Releases Section](https://github.com/SasanLabs/VulnerableApp/releases) కు వెళ్లి తాజా విడుదలైన version యొక్క JAR file ను Download చేయండి.
2. Download చేసిన JAR file ను Project root directory లో ఉంచి, అదే directory లో Terminal తెరవండి.
3. ఈ command రన్ చేయండి:

   ```bash
   java -jar VulnerableApp-*
   ```

4. Browser తెరిచి `http://localhost:9090/VulnerableApp` ను సందర్శించండి. అక్కడ VulnerableApp యొక్క Legacy User Interface కనిపిస్తుంది.

## ప్రాజెక్ట్‌ను నిర్మించడం (Building the project)

ఈ ప్రాజెక్ట్‌ను Build చేసి ఉపయోగించడానికి రెండు మార్గాలు ఉన్నాయి:

**1. Docker application గా**

స్థానికంగా Build చేసిన VulnerableApp image ను Modern UI తో పరీక్షించడానికి క్రింది scripts ను ఉపయోగించండి:

1. మీ కంప్యూటర్‌లో JDK 17, Docker మరియు Docker Compose ఇన్‌స్టాల్ అయి ఉన్నాయని నిర్ధారించుకోండి.

2. Project root directory నుండి ఈ script ను Run చేయండి:

   - Windows: `.\scripts\testWithModernUI.bat`
   - Linux/Mac: `./scripts/testWithModernUI.sh`

ఈ script స్థానిక మార్పులతో `sasanlabs/owasp-vulnerableapp:unreleased` Docker image ను Build చేసి, `docker-compose.local.yml` ఉపయోగించి స్థానిక application stack ను ప్రారంభిస్తుంది. అయితే, ఈ workflow లో JSP మరియు PHP services చేర్చబడలేదు. కాబట్టి, ఈ services ను ఈ విధానంతో పరీక్షించలేరు.

3. Browser లో `http://localhost` ను సందర్శించండి.
4. Mailpit కోసం `http://localhost/mailpit/` ను సందర్శించండి.

**2. Spring Boot application గా**

Spring Boot application గా రన్ చేయడం ద్వారా Legacy UI లేదా REST API ఉపయోగించవచ్చు. అంతేకాకుండా Debugging మరియు సమస్యలను పరిష్కరించే సదుపాయం కూడా ఉంటుంది. ఇది సులభమైన మార్గం.

1. మీకు నచ్చిన IDE లో Project ను Import చేసి Run చేయండి.
2. Browser తెరిచి `http://localhost:9090/VulnerableApp` ను సందర్శించండి. ఇక్కడ VulnerableApp Legacy User Interface కనిపిస్తుంది. దీన్ని Debug మరియు Test చేయడానికి ఉపయోగించవచ్చు.

## ప్రాజెక్ట్‌కు సహకరించడం (Contributing to Project)

ఈ ప్రాజెక్ట్‌కు మీరు అనేక విధాలుగా సహకరించవచ్చు:

1. మీరు Developer అయి ఈ ప్రాజెక్ట్‌లో ప్రారంభించాలనుకుంటే, [Issues](https://github.com/SasanLabs/VulnerableApp/issues) జాబితాను పరిశీలించండి. అందులో `good first issue` అని గుర్తించిన Issues ప్రారంభించడానికి అనువుగా ఉంటాయి.

2. మీరు Developer లేదా Security Professional అయి కొత్త Vulnerability type జోడించాలనుకుంటే, ఈ command ద్వారా Sample Vulnerability ను Generate చేయవచ్చు:

   ```bash
   ./gradlew GenerateSampleVulnerability
   ```

   ఇది placeholders మరియు comments కలిగిన Sample Vulnerability template ను రూపొందిస్తుంది. మార్పు చేసిన files వివరాలను command logs లేదా GitHub history లో చూడవచ్చు. ఆ files లోని placeholders ను పూరించి Project ను Build చేయడం ద్వారా మీ మార్పుల ఫలితాన్ని పరిశీలించవచ్చు.

3. ఈ ప్రాజెక్ట్‌ను ప్రచారం చేయడం లేదా దాని అభివృద్ధికి సహకరించడం ద్వారా మీరు భాగస్వామ్యం కావాలనుకుంటే, Discussions section లేదా Issues లో మీ ఆలోచనలను పంచుకోవచ్చు. వాటి గురించి మనం చర్చించవచ్చు.

## Modern UI తో Testing చేయడం (Testing with Modern UI)

VulnerableApp-facade అనేది VulnerableApp కోసం ఆధునిక User Interface ను అందిస్తుంది.

మీరు చేసిన Local changes ను Modern UI తో పరీక్షించడానికి ఈ దశలను అనుసరించండి:

1. **ముందస్తు అవసరాలు (Prerequisites):** మీ కంప్యూటర్‌లో JDK 17, Docker మరియు Docker Compose ఇన్‌స్టాల్ అయి ఉన్నాయని నిర్ధారించుకోండి.

2. **Testing Script ను Run చేయండి:**

   - Windows లో: `.\scripts\testWithModernUI.bat`
   - Linux/Mac లో: `./scripts/testWithModernUI.sh`

   ఈ Script మీ Local changes ను Docker image (`sasanlabs/owasp-vulnerableapp:unreleased`) గా Build చేస్తుంది. అలాగే `docker-compose.local.yml` ఉపయోగించి స్థానిక application stack ను ప్రారంభిస్తుంది. అయితే, ఈ workflow లో JSP మరియు PHP services చేర్చబడలేదు. కాబట్టి, ఈ services ను ఈ విధానంతో పరీక్షించలేరు.

3. **UI ను Access చేయడం:** Modern UI లో మీ మార్పులను చూడటానికి `http://localhost` ను సందర్శించండి.

4. **Mailpit ను Access చేయడం:** Local SMTP server ద్వారా అందుకున్న emails చూడటానికి `http://localhost/mailpit/` ను సందర్శించండి.

## ఉపయోగించిన Technologies (Technologies used)

- Java 17
- Spring Boot
- ReactJS
- JavaScript/TypeScript

### Embedded H2 Database కు కనెక్ట్ అవడం

Browser ద్వారా Database ను Access చేయడానికి ఈ URL ను సందర్శించండి:

`http://localhost:9090/VulnerableApp/h2`

**Database Connection వివరాలు:**

```properties
JDBC Url: jdbc:h2:mem:testdb
User Name: admin
Password: hacker
```

## ప్రస్తుతం పరిష్కరించబడిన Vulnerability రకాలు

1. [JWT Vulnerability](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/jwt/)
2. [Command Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/commandInjection)
3. [Cryptography Failures](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cryptographicFailures)
4. [File Upload Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/fileupload)
5. [Path Traversal Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/pathTraversal)
6. [SQL Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection)
   1. [Error Based SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/ErrorBasedSQLInjectionVulnerability.java)
   2. [Union Based SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/UnionBasedSQLInjectionVulnerability.java)
   3. [Blind SQLi](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/sqlInjection/BlindSQLInjectionVulnerability.java)
7. [XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss)
   1. [Persistent XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/persistent)
   2. [Reflected XSS](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xss/reflected)
8. [XXE](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/xxe)
9. [Open Redirect](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect)
   1. [HTTP 3xx Status code based](https://github.com/SasanLabs/VulnerableApp/blob/master/src/main/java/org/sasanlabs/service/vulnerability/openRedirect/Http3xxStatusCodeBasedInjection.java)
10. [SSRF](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ssrf)
11. [IDOR](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/idor)
12. [Clickjacking](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/clickjacking)
13. [LDAP Injection](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/ldapInjection)
14. [Authentication Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/authentication)
15. [Password Reset Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/passwordReset)
16. [Insecure Deserialisation](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/deserialization)
17. [Session Management](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/sessionManagement)
18. [OTP Based Vulnerability](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/otp)
19. [Cache Poisoning](https://github.com/SasanLabs/VulnerableApp/tree/master/src/main/java/org/sasanlabs/service/vulnerability/cachePoisoning)

> **భద్రతా రంగంలో కొత్తవారా?** ఈ Vulnerabilities గురించి తెలుసుకోవడానికి:
> [OWASP Vulnerabilities list](https://community.owasp.org/vulnerabilities/)
> మరియు [CWE Top N lists](https://cwe.mitre.org/scoring/index.html#top_n_lists) చూడండి.

## మీ Scanner ను Benchmark చేయడం (Benchmarking your scanner)

VulnerableApp లో Scanner గుర్తించిన ఫలితాలను ప్రాజెక్ట్‌లో ముందుగానే పొందుపరిచిన వాస్తవ vulnerability వివరాలతో పోల్చి అంచనా వేసే Comparator అందుబాటులో ఉంది. ఇది Coverage, Missed మరియు Unmatched ఫలితాలతో కూడిన Report ను రూపొందిస్తుంది.

DAST మరియు SAST Scanner లు రెండింటికీ ఒకే Endpoint ద్వారా మద్దతు అందించబడుతుంది:

![Scanner Benchmark](https://raw.githubusercontent.com/SasanLabs/VulnerableApp/master/docs/gifs/scanner-benchmark.gif)

- **Endpoint:** `POST http://<baseurl>/VulnerableApp/scanner/benchmark`
- **Request body:** మీ Scanner కు సరిపోయే JSON format ను ఎంచుకోండి:
  - **DAST:** `{ tool, scanType: "DAST", findings: [ { url, method, cwe, wascId } ] }`
    - `scanType` ఇవ్వకపోతే దాని default value `DAST` గా ఉంటుంది.
    - `type`, `cwe`, `wascId` fields ఒక్కొక్కటి optional. వీటిలో ఏ ఒక్క field సరిపోలినా సరిపోతుంది.
  - **SAST:** `{ tool, scanType: "SAST", findings: [ { filePath, line, cwe, type } ] }`
- **Response body** మరియు Disk లోని `benchmarks/<tool>-results.json` ఫైల్‌లో Coverage Report అందించబడుతుంది.

Scanner ను స్వయంగా Run చేయడం ఈ ప్రక్రియలో భాగం కాదు. మీరు JSON data ను అందించాలి.

పూర్తి Input/Output schemas, matching rules, canonical vulnerability-type vocabulary మరియు `curl` ఉదాహరణల కోసం [benchmarks/README.md](https://github.com/SasanLabs/VulnerableApp/blob/master/benchmarks/README.md) చూడండి.

## సంప్రదించండి (Contact)

ప్రాజెక్ట్‌కు సంబంధించిన ఏవైనా దశలను అనుసరించడంలో లేదా ప్రాజెక్ట్ లక్ష్యాలను అర్థం చేసుకోవడంలో మీకు ఇబ్బంది ఎదురైతే, karan.sasan@owasp.org కు Email పంపండి లేదా [Issue](https://github.com/SasanLabs/VulnerableApp/issues) నమోదు చేయండి. మీకు సహాయం చేయడానికి మేము మా వంతు ప్రయత్నం చేస్తాము.

## డాక్యుమెంటేషన్ మరియు ఇతర సూచనలు (Documentation and References)

1. [OWASP Spotlight సిరీస్‌లో ప్రాజెక్ట్ పరిచయం](https://m.youtube.com/watch?v=hoCxzQQugZc&list=PLUKo5k_oSrfOTl27gUmk2o-NBKvkTGw0T&pp=iAQB)
2. [OWASP Spotlight సిరీస్ పరిచయ వీడియో](https://www.youtube.com/watch?v=HRRTrnRgMjs)
3. [డాక్యుమెంటేషన్](https://sasanlabs.github.io/VulnerableApp)
4. [Design Documentation](https://sasanlabs.github.io/VulnerableApp/DesignDocumentation.html)
5. [OWASP VulnerableApp](https://owasp.org/www-project-vulnerableapp/)
6. [పరిచయ వీడియో](https://www.youtube.com/watch?v=AjL4B-WwrrA&ab_channel=OwaspVulnerableApp)

### Blogs

1. [OWASP VulnerableApp పరిచయం - Medium Article](https://hussaina-begum.medium.com/an-extensible-vulnerable-application-for-testing-the-vulnerability-scanning-tools-cc98f0d94dbc)
2. [OWASP VulnerableApp పరిచయం - Blogspot Post](https://hussaina-begum.blogspot.com/2020/10/an-extensible-vulnerable-application.html)
3. [Kenji Nakajima ద్వారా OWASP VulnerableApp పరిచయం](https://jpn.nec.com/cybersecurity/blog/220520/index.html)
4. [VulnerableApp ను ఉపయోగించే Gen AI ఆధారిత ప్లాట్‌ఫారమ్ Shannon](https://qiita.com/fiord/items/9351bcff6d646862f181)
5. [నేను OWASP ZAP File Upload Addon ను రూపొందించాను. దానికి VulnerableApp-Facade ఎందుకు అవసరమైంది?](https://medium.com/p/52c4f2226ed3)

### OWASP VulnerableApp వినియోగం (Usage of OWASP VulnerableApp)

1. [ప్రపంచవ్యాప్తంగా విద్యా రంగంలో ఉన్న ఆసక్తిని చూడండి](../../Usage.md)

### సమస్యల పరిష్కారానికి సూచనలు (Troubleshooting references)

1. [SQL Injection Vulnerability ను Exploit చేయడం గురించి Reddit చర్చ](https://www.reddit.com/r/hacking/comments/11wtf17/owasp_vulnerableappfacade_sql_injection/)
