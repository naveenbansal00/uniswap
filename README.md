<h1 align="center">
  <img src="docs/brand/uniswap-cover.png" alt="UniSwap, the Thapar campus marketplace" width="1280">
</h1>

<p align="center">
  <strong><a href="https://uniswap-campus.onrender.com/">Open UniSwap ↗</a></strong>
  &nbsp;·&nbsp; <a href="#screenshots">Screenshots</a>
  &nbsp;·&nbsp; <a href="#run-locally">Run locally</a>
  &nbsp;·&nbsp; <a href="https://github.com/naveenbansal00/uniswap/releases/latest">Releases</a>
</p>

<p align="center">
  <a href="https://github.com/naveenbansal00/uniswap/actions/workflows/ci.yml"><img src="https://github.com/naveenbansal00/uniswap/actions/workflows/ci.yml/badge.svg" alt="CI build and tests"></a>
  <a href="https://docs.oracle.com/en/java/javase/17/"><img src="https://img.shields.io/badge/Java-17-174936" alt="Java 17"></a>
  <a href="https://docs.spring.io/spring-boot/3.5/"><img src="https://img.shields.io/badge/Spring%20Boot-3.5-174936" alt="Spring Boot 3.5"></a>
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-174936" alt="MIT License"></a>
</p>

UniSwap helps Thapar students find second-hand textbooks, tech, and campus essentials. Students can browse listings, send a purchase request, and arrange payment and pickup on campus.

## Try the live site

Browse the [marketplace](https://uniswap-campus.onrender.com/items#marketplace) or [sign in](https://uniswap-campus.onrender.com/login) to view sample trade history.

| Demo email | Demo password |
| --- | --- |
| `demo@thapar.edu` | `UniSwap-Demo-2026!` |

The demo is a read-only Student account with fictional data. The free Render service can take a few minutes to wake after inactivity.

## Screenshots

<table>
  <tr>
    <th>Purchase requests</th>
    <th>Super Admin dashboard</th>
  </tr>
  <tr>
    <td width="50%"><a href="docs/screenshots/uniswap-checkout.jpg"><img src="docs/screenshots/uniswap-checkout.jpg" alt="Purchase request review with cart and request details" width="640"></a></td>
    <td width="50%"><a href="docs/screenshots/uniswap-admin.jpg"><img src="docs/screenshots/uniswap-admin.jpg" alt="Super Admin dashboard for accounts, listings, and reports" width="640"></a></td>
  </tr>
</table>

[Full desktop marketplace](docs/screenshots/uniswap-desktop.jpg) · [Mobile marketplace](docs/screenshots/uniswap-mobile.jpg)

## Features

| Workflow | What you can do |
| --- | --- |
| **Discover** | Search by keyword and filter by category, price, and condition. Save listings in your browser. |
| **List and trade** | Post items with photos, submit purchase requests, and accept, reject, or cancel requests. Review completed trades in your history. |
| **Verify student accounts** | Register with a Thapar email and a one-time code, then sign in and manage your profile. |
| **Moderate** | Report listings and trades. Moderators oversee marketplace activity, and Super Admins can resolve reports, manage roles, and configure platform settings. |

## Architecture

```mermaid
flowchart LR
    Browser["Browser · Thymeleaf, CSS, JavaScript"] --> Security["Spring Security"]
    Security --> MVC["Spring MVC controllers"]
    MVC --> Services["Java business services"]
    Services --> JPA["Spring Data JPA + Hibernate"]
    JPA --> DB[("H2 or MySQL")]
    Services --> Mail["SMTP"]
```

The purchase service uses a transaction and a row lock when a seller accepts a request. It records the trade and rejects competing requests together, so an item cannot be sold twice through UniSwap.

| Layer | Stack |
| --- | --- |
| Application | Java 17, Spring Boot, Spring MVC, Spring Security |
| Interface | Thymeleaf, CSS, JavaScript |
| Storage and email | Spring Data JPA, Hibernate, H2 or MySQL, SMTP |
| Build and delivery | Maven, JUnit, MockMvc, Node.js tests, Docker, GitHub Actions |

## Run locally

Install Java 17 and Maven, then run the following commands.

```bash
git clone https://github.com/naveenbansal00/uniswap.git
cd uniswap
mvn -B verify
java -jar target/uniswap-1.0.0.jar --server.address=127.0.0.1 --spring.h2.console.enabled=false
```

Open [localhost:8083](http://localhost:8083/). The default H2 database resets on restart. Use the [.env.example](.env.example) settings and [operations guide](docs/OPERATIONS.md) for persistent storage, SMTP, or Super Admin setup.

<details>
  <summary>Run the isolated demo locally</summary>

  After building the project, start it with the demo profile and use the login details above.

  ```bash
  UNISWAP_DEMO_PASSWORD='UniSwap-Demo-2026!' java -jar target/uniswap-1.0.0.jar --spring.profiles.active=demo --server.address=127.0.0.1
  ```

  Open [localhost:8083](http://localhost:8083/).

</details>

Run the same Java and JavaScript checks used by CI.

```bash
mvn -B verify
node --test src/test/javascript/*.test.cjs
```

<details>
  <summary>Project layout</summary>

  - [src/main](src/main) contains the Java application, templates, and static assets.
  - [src/test](src/test) contains Java and JavaScript tests.
  - [database](database) contains the MySQL schema and migrations.
  - [docs](docs) contains the operations guide, screenshots, and artwork.
  - [scripts](scripts) contains local administration and email tools.
  - [.github/workflows](.github/workflows) contains the CI workflow.

</details>

## Developer and license

**[Naveen Bansal](https://github.com/naveenbansal00)** is the developer, author, and maintainer of UniSwap.

UniSwap uses the [MIT License](LICENSE). Dependencies retain their respective licenses. See [third-party notices](THIRD_PARTY_NOTICES.md).
