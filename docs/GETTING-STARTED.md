---
layout: default
title: Getting Started
nav_order: 6
---

# Getting Started with OWASP VulnerableApp

Welcome to OWASP VulnerableApp!

This guide is designed for beginners who are new to VulnerableApp and want to learn how to set it up and explore its features.

## What is OWASP VulnerableApp?

OWASP VulnerableApp is an intentionally vulnerable web application developed to help developers, security researchers, and students learn about web application security.

It provides different vulnerability scenarios that can be used to:

- Understand common web application vulnerabilities.
- Practice application security testing in a controlled environment.
- Learn how security scanners identify vulnerabilities.
- Evaluate and compare the effectiveness of security testing tools.

The application contains intentionally vulnerable features for educational and testing purposes.

## Who can use this guide?

This guide is intended for:

- Students learning application security.
- Beginners exploring ethical hacking and penetration testing.
- Developers interested in understanding web vulnerabilities.
- Security researchers evaluating vulnerability scanners.

By the end of this guide, you will know how to start VulnerableApp locally, access its web interface, and explore its basic features.

## Prerequisites

Before setting up OWASP VulnerableApp, make sure you have the following installed:

### 1. Docker Desktop

Docker is used to run VulnerableApp and its supporting services inside containers.

- Download [Docker Desktop](https://www.docker.com/products/docker-desktop/).
- Install Docker Desktop for your operating system.
- Start Docker Desktop and wait until the Docker Engine is running.

### 2. Git

Git is used to download the VulnerableApp source code from GitHub.

- Download [Git](https://git-scm.com/downloads).
- Install Git using the recommended settings.

### 3. Web Browser

Use a modern web browser such as Google Chrome, Mozilla Firefox, or Microsoft Edge to access the application.

### 4. Internet Connection

A stable internet connection is required to download the Docker images and supporting AI models during the initial setup.

### Verify the installation

Open a terminal (PowerShell on Windows) and run:

```bash
docker --version
docker compose version
git --version
```

If the commands display version numbers, the required tools are available.

**Note:** Docker Desktop includes Docker Compose. If Docker commands are not recognized, check whether Docker Desktop is installed and running. Restart your terminal after installation if necessary.

## Running VulnerableApp using Docker

Docker Compose is the recommended way to run the complete VulnerableApp environment. It starts the application along with its supporting services.

### Step 1: Clone the repository

Open PowerShell or a terminal and run:

```bash
git clone https://github.com/SasanLabs/VulnerableApp.git
```

Navigate into the project directory:

```bash
cd VulnerableApp
```

### Step 2: Download the Docker images

Run the following command to download the required Docker images:

```bash
docker compose pull
```

### Step 3: Start VulnerableApp

Start the application and its supporting services:

```bash
docker compose up
```

Docker Compose will start the configured services. The first startup may take some time because several Docker images and AI models need to be downloaded and initialized.

Make sure you have a stable internet connection and sufficient disk space.

Keep this terminal running while you use the application.

### Step 4: Open the application

Once the services have started, open your web browser and visit:

**http://localhost**

You should see the OWASP VulnerableApp user interface.

### Step 5: Access Mailpit

VulnerableApp also provides Mailpit to view emails captured by its local SMTP server.

Open:

**http://localhost/mailpit/**

This allows you to inspect emails generated during application testing.

## Running VulnerableApp without LLM Containers

If you want to explore the core VulnerableApp functionality without starting the LLM-related containers, you can use the `docker-compose.without_llm.yml` configuration file.

This configuration starts the main VulnerableApp services without enabling LLMForge integration.

### Step 1: Start VulnerableApp without LLM containers

From the project root directory, run:

```bash
docker compose -f docker-compose.without_llm.yml up -d
```

### Step 2: Check the running containers

Verify that the services have started successfully:

```bash
docker compose -f docker-compose.without_llm.yml ps
```

### Step 3: Access the application

Open your web browser and visit:

**http://localhost**

You can also access Mailpit at:

**http://localhost/mailpit/**

### Step 4: Stop the application

When you have finished exploring VulnerableApp, run:

```bash
docker compose -f docker-compose.without_llm.yml down
```

**Note:** Use the same `-f docker-compose.without_llm.yml` option when running Docker Compose commands for this configuration.

## Stopping VulnerableApp

When you have finished exploring VulnerableApp, you can stop the running containers.

### Step 1: Stop the application

If Docker Compose is running in your terminal, press:

```bash
Ctrl + C
```

### Step 2: Stop and remove the containers

Run the following command from the project root directory:

```bash
docker compose down
```

This stops and removes the containers created by Docker Compose.

**Note:** Named Docker volumes are preserved, so application data stored in those volumes is not removed.

To start the application again, navigate to the project root directory and run:

```bash
docker compose up
```

## Troubleshooting

Here are some common problems you may encounter while running VulnerableApp and how to resolve them.

### 1. Docker is not running

**Problem:** You see an error saying that Docker cannot connect to the Docker daemon.

**Solution:**

- Open Docker Desktop.
- Wait until the Docker Engine has started.
- Run the Docker command again.

### 2. Docker commands are not recognized

**Problem:** PowerShell does not recognize the `docker` command.

**Solution:**

- Check whether Docker Desktop is installed.
- Restart PowerShell after installation.
- Verify Docker installation using `docker --version`.

### 3. Application is not opening

**Problem:** You cannot access `http://localhost` in your browser.

**Solution:**

- Check whether Docker Compose is still running.
- Make sure the application containers have started successfully.
- Check whether another application is already using port 80.
- Check the container logs for errors using:

```bash
docker compose logs
```

### 4. First startup takes a long time

**Problem:** The application takes longer than expected to start.

**Solution:**

- Wait for the required Docker images and AI models to download.
- Make sure you have a stable internet connection.
- Check Docker Desktop to see whether the containers are still starting.
- Avoid closing Docker Desktop while the services are initializing.

### 5. A container fails to start

**Problem:** One or more services fail during startup.

**Solution:**

Check the status of the containers:

```bash
docker compose ps
```

View the logs of a particular service:

```bash
docker compose logs VulnerableApp-facade
```

You can replace `VulnerableApp-facade` with another service name shown in the container status.

## Security Precautions

OWASP VulnerableApp intentionally contains vulnerable application scenarios. Therefore, follow these precautions:

- Run the application only in a local environment, virtual machine, or container.
- Never expose the application directly to the public internet.
- Do not use real passwords, personal information, or sensitive data while testing.
- Use the application only for educational purposes, security testing, and authorized research.
- Stop the application when you have finished testing.

**Important:** VulnerableApp is intentionally vulnerable. Do not deploy it in a production environment.

## Running VulnerableApp using a Standalone JAR

If you do not want to use Docker, you can run VulnerableApp using its standalone Java application.

### Prerequisites

- Java 17 or a compatible Java runtime.
- A web browser.

Verify Java installation:

```bash
java -version
```

### Step 1: Download the latest release

Visit the [VulnerableApp Releases page](https://github.com/SasanLabs/VulnerableApp/releases).

Download the JAR file from the latest release.

### Step 2: Open the directory containing the JAR file

Move the downloaded JAR file into your preferred directory and open a terminal in that directory.

### Step 3: Run the application

Execute the following command, replacing the placeholder with the actual downloaded JAR filename:

```bash
java -jar <downloaded-jar-file-name>.jar
```

For example, if your downloaded file is named `VulnerableApp-1.0.jar`, use:

```bash
java -jar VulnerableApp-1.0.jar
```

### Step 4: Access the application

Open your browser and visit:

**http://localhost:9090/VulnerableApp**

You should now see the legacy VulnerableApp user interface.

**Note:** The standalone JAR provides the legacy interface. Use the Docker Compose method to run the full application stack with the modern interface and supporting services.

## Video Learning Resources

New to OWASP VulnerableApp? These existing videos can help you understand the project and explore its purpose.

### 1. OWASP Spotlight – VulnerableApp Overview

Watch the OWASP Spotlight playlist for an introduction to VulnerableApp and its features.

[Watch the OWASP Spotlight playlist on YouTube](https://www.youtube.com/watch?v=hoCxzQQugZc&list=PLUKo5k_oSrfOTl27gUmk2o-NBKvkTGw0T)

### 2. OWASP Spotlight Overview Video

Learn more about the project through this overview video.

[Watch the overview video](https://www.youtube.com/watch?v=HRRTrnRgMjs)

### 3. OWASP VulnerableApp Overview

Explore another introduction to OWASP VulnerableApp.

[Watch the VulnerableApp overview video](https://www.youtube.com/watch?v=AjL4B-WwrrA&ab_channel=OwaspVulnerableApp)

### Additional Documentation

For more information, explore:

- [Official VulnerableApp Documentation](https://sasanlabs.github.io/VulnerableApp/)
- [Design Documentation](https://sasanlabs.github.io/VulnerableApp/DesignDocumentation.html)
- [OWASP VulnerableApp Project Page](https://owasp.org/projects/vulnerableapp)
- [VulnerableApp GitHub Repository](https://github.com/SasanLabs/VulnerableApp)

**Learning suggestion:** Start with the overview videos, follow the Getting Started instructions, and then explore the application in your local environment.