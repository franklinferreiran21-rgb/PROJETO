# Tiro no Alvo

Projeto Android nativo em Java para um jogo de tiro em primeira pessoa, com renderização OpenGL ES 2.0 e backend Cloudflare Workers + D1 para autenticação e economia.

## Estrutura real do repositório

```text
Projeto/
├── app/
│   ├── build.gradle
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/
│       │   ├── res/
│       │   └── java/com/Tironoalvo/game/
│       │       ├── auth/
│       │       │   ├── AuthClient.java
│       │       │   ├── EconomyClient.java
│       │       │   └── SessionStore.java
│       │       ├── game/
│       │       │   ├── GameSurface.java
│       │       │   └── render/WorldRenderer.java
│       │       ├── input/JoystickView.java
│       │       └── ui/
│       │           ├── MainActivity.java
│       │           ├── AwmLoadingView.java
│       │           └── FireParticlesView.java
│       └── test/
├── cloudflare/
│   ├── auth-worker.js
│   ├── migrations/
│   ├── ECONOMY.md
│   └── README.md
├── docs/
│   ├── ARCHITECTURE.md
│   ├── API.md
│   ├── SECURITY.md
│   └── PROJECT_STRUCTURE.md
├── build.gradle
├── settings.gradle
├── gradle.properties
└── README.md
```

## Módulos e responsabilidades

- **Android (app):** interface, entrada por toque, ciclo do jogo e apresentação dos dados recebidos do servidor.
- **auth:** login, sessão, armazenamento seguro do token e cliente HTTP da economia.
- **game:** superfície OpenGL e renderização; não deve conter regras de conta ou carteira.
- **input:** joystick e controles de toque.
- **cloudflare:** API Worker e migrações SQL do D1.
- **docs:** arquitetura, rotas, segurança e mapa de pastas.

## Backend

- Worker: `tironoalvo-auth`
- Endpoint: `https://tironoalvo-auth.franklinferreiran21.workers.dev`
- D1: `tironoalvo-auth`
- Binding: `AUTH_DB`

A documentação de rotas está em [docs/API.md](docs/API.md). A autenticação e os limites conhecidos estão em [docs/SECURITY.md](docs/SECURITY.md). A economia tem regras próprias em [cloudflare/ECONOMY.md](cloudflare/ECONOMY.md).

## Economia

O servidor é a fonte de verdade para dinheiro, diamantes, missões e compras. Novas regras de saldo, recompensas e preços devem ser implementadas e validadas no Worker/D1, nunca confiadas ao cliente Android.

## Estado e limitações

A estrutura acima descreve os arquivos existentes no repositório; não significa que todos os sistemas planejados já estejam implementados. O renderizador e os sistemas de mundo ainda são uma base em desenvolvimento. Não há, nesta organização, promessa de que o APK foi compilado ou testado em aparelho.

## Compilar

Abra o repositório como projeto Gradle Android no JStudio/Android IDE, sincronize com o Android SDK compatível com `app/build.gradle` e compile o módulo `app`. Consulte [docs/PROJECT_STRUCTURE.md](docs/PROJECT_STRUCTURE.md) antes de adicionar novas classes.
