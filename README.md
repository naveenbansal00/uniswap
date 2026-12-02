# UniSwap

[![Java 17](https://img.shields.io/badge/Java-17-1f5e46)](https://docs.oracle.com/en/java/javase/17/) [![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5-6DB33F)](https://docs.spring.io/spring-boot/3.5/) [![License: MIT](https://img.shields.io/badge/License-MIT-1f5e46)](LICENSE) [![CI](https://github.com/naveenbansal00/uniswap/actions/workflows/ci.yml/badge.svg)](https://github.com/naveenbansal00/uniswap/actions/workflows/ci.yml)

UniSwap helps Thapar students find and exchange second-hand books, electronics, and campus essentials. Searchable listings and recorded purchase requests make it easier to see what's available and keep track of exchanges.

## Try the demo

**[Open the live UniSwap demo](https://uniswap-campus-demo.onrender.com/)** · [Sign in](https://uniswap-campus-demo.onrender.com/login)

| Demo login | Value |
| --- | --- |
| Email | `demo@thapar.edu` |
| Password | `UniSwap-Demo-2026!` |

The read-only Student account can browse sample listings and trade history. Each restart rebuilds the fictional dataset. Render’s free service sleeps after inactivity, so the first page can take a few minutes to load.

Run the same demo locally with Maven and Java.

```bash
mvn -B package
UNISWAP_DEMO_PASSWORD='UniSwap-Demo-2026!' java -jar target/uniswap-1.0.0.jar --spring.profiles.active=demo
```

Open [localhost:8083](http://localhost:8083/).

## Screenshots

![UniSwap marketplace with search, category filters, and listings](docs/screenshots/uniswap-desktop.jpg)

[Mobile layout](docs/screenshots/uniswap-mobile.jpg) · [Request checkout](docs/screenshots/uniswap-checkout.jpg) · [Super Admin dashboard](docs/screenshots/uniswap-admin.jpg)

## Features

- College-email OTP registration, sign-in, and editable student profiles.
- Keyword search and category, price, and condition filters that update in place.
- Seller listings with photo preview, browser-local saved items, and a purchase-request cart.
- Request acceptance, rejection, and cancellation, plus trade history and seller reviews.
- Student reporting, moderator tools, and Super Admin controls for approvals, roles, disputes, and marketplace settings.

## Architecture and stack

```mermaid
flowchart LR
    Browser["Browser · Thymeleaf, CSS, JavaScript"] --> Security["Spring Security"]
    Security --> MVC["Spring MVC controllers"]
    MVC --> Services["Java business services"]
    Services --> JPA["Spring Data JPA + Hibernate"]
    JPA --> DB[("H2 or MySQL")]
    Services --> Mail["SMTP"]
```

Java 17, Spring Boot, Maven, and JUnit/MockMvc. The purchase service uses a transaction and a row lock when a seller accepts a request. The application records the trade and rejects competing requests together. Payment and pickup are arranged offline.

## Run UniSwap locally

Install Java 17 and Maven.

```bash
git clone https://github.com/naveenbansal00/uniswap.git
cd uniswap
mvn -B verify
java -jar target/uniswap-1.0.0.jar --server.address=127.0.0.1 --spring.h2.console.enabled=false
```

Open [localhost:8083](http://localhost:8083/). The default H2 database resets on restart. To keep local data, export a file-based `SPRING_DATASOURCE_URL` from [.env.example](.env.example). For MySQL, SMTP and Super Admin setup, see the [operations guide](docs/OPERATIONS.md).

```bash
mvn -B verify
node --test src/test/javascript/*.test.cjs
```

## Project layout

- `src/main` — Java application, templates, and static assets.
- `src/test` — Java and JavaScript tests.
- `database` — MySQL schema and additive migrations.
- `docs` — operations guide and screenshots.
- `scripts` — optional local administration and email tools.
- `.github/workflows` — automated build and tests.

## Developer and license

**Naveen Bansal** is the developer, author, and maintainer of this release. [GitHub profile](https://github.com/naveenbansal00)

UniSwap source is licensed under the [MIT License](LICENSE). Dependencies retain their respective licenses. See [third-party notices](THIRD_PARTY_NOTICES.md).
