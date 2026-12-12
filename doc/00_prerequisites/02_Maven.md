# Install Apache Maven

All three services are Maven projects (`pom.xml`). The repo has **no Maven wrapper** (`mvnw`) yet, so you need `mvn` installed. Use **Maven 3.9.x**. These notes are tested with **3.9.16**.

> 💡 Install [Java 25](01_Java_25.md) first. Maven runs on the JDK in `JAVA_HOME`.

## Contents

1. [Check what you have](#1--check-what-you-have)
2. [Install on Linux (official binary)](#2--install-on-linux-official-binary)
3. [Other ways to install](#3--other-ways-to-install)
4. [Verify](#4--verify)
5. [Upgrade later](#5--upgrade-later)

---

## 1. 🔍 Check what you have

```bash
mvn -version
```

If it prints `Apache Maven 3.9.x` and `Java version: 25...`, you are done. If it prints `command not found`, install it below.

---

## 2. 🐧 Install on Linux (official binary)

This installs the official Apache build into `/opt`.

### Step 1 — Download it and check the file

```bash
cd /tmp
wget https://archive.apache.org/dist/maven/maven-3/3.9.16/binaries/apache-maven-3.9.16-bin.tar.gz
wget https://archive.apache.org/dist/maven/maven-3/3.9.16/binaries/apache-maven-3.9.16-bin.tar.gz.sha512
echo "$(cat apache-maven-3.9.16-bin.tar.gz.sha512)  apache-maven-3.9.16-bin.tar.gz" | sha512sum -c -
```

The last command must print `apache-maven-3.9.16-bin.tar.gz: OK`. If it does not, delete the file and download it again. Do not continue with a file that fails the check.

### Step 2 — Extract it into `/opt`

```bash
sudo tar -xzf apache-maven-3.9.16-bin.tar.gz -C /opt
sudo ln -sfn /opt/apache-maven-3.9.16 /opt/maven
```

`/opt/maven` is a link to the real folder. Your `PATH` uses the link, so an upgrade only moves the link (see [§5](#5--upgrade-later)).

### Step 3 — Add Maven to `PATH`

```bash
cat >> ~/.bashrc <<'MVN'

# Apache Maven
export MAVEN_HOME="/opt/maven"
export PATH="$MAVEN_HOME/bin:$PATH"
MVN
source ~/.bashrc
```

### Step 4 — Clean up

```bash
rm /tmp/apache-maven-3.9.16-bin.tar.gz /tmp/apache-maven-3.9.16-bin.tar.gz.sha512
```

---

## 3. 📦 Other ways to install

| OS | Command | Note |
|---|---|---|
| Ubuntu / Debian | `sudo apt install maven` | One command, but often an older version (3.8.x or an older 3.9.x) |
| macOS | `brew install maven` | Usually up to date |
| Windows | `winget install Apache.Maven` (or `choco install maven`) | Or unzip the binary from [maven.apache.org](https://maven.apache.org/download.cgi) and add its `bin` folder to `PATH` |

Check the version afterwards with `mvn -version`. Any 3.9.x works for this repo.

---

## 4. ✅ Verify

```bash
mvn -version
```

Expected output (the details depend on your machine):

```text
Apache Maven 3.9.16
Maven home: /opt/maven
Java version: 25.0.5, vendor: ..., runtime: /usr/lib/jvm/jdk-25.0.5
```

Check the **Java version** line. If it shows 17 (or another old version), `JAVA_HOME` still points to the old JDK — fix it in [Java 25 §5](01_Java_25.md#5--set-java_home).

Then build a service:

```bash
cd accounts
mvn clean package
```

It must end with `BUILD SUCCESS`. The first build downloads dependencies into `~/.m2/repository`, so it is slow once.

---

## 5. 🔄 Upgrade later

Install the new version next to the old one, then move the link:

```bash
sudo tar -xzf apache-maven-<new-version>-bin.tar.gz -C /opt
sudo ln -sfn /opt/apache-maven-<new-version> /opt/maven
mvn -version
```

`~/.bashrc` stays the same. Remove the old folder from `/opt` when you no longer need it.

---

Back: [Prerequisites](README.md)
