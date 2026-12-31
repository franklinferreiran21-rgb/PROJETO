# Projeto FPS 3D

Base de um jogo Android nativo em Java, organizado para desenvolvimento incremental e edição no JStudio IDE.

## Conceito
- FPS em primeira pessoa.
- Câmera livre em primeira pessoa.
- Base para mapa aberto 3D.
- Analógico virtual no lado esquerdo.
- Arrastar o lado direito da tela para controlar a visão.

## Tecnologias
- Java nativo para Android.
- OpenGL ES 2.0 por meio de `GLSurfaceView`.
- Gradle / Android Gradle Plugin.

## Estrutura do projeto

```text
Projeto/
├── app/
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── assets/
│       │   │   └── README.md
│       │   └── java/com/franklin/projeto/
│       │       ├── ui/
│       │       │   └── MainActivity.java
│       │       ├── game/
│       │       │   ├── GameSurface.java
│       │       │   ├── render/
│       │       │   │   └── WorldRenderer.java
│       │       │   └── world/
│       │       │       └── README.md
│       │       └── input/
│       │           └── JoystickView.java
│       └── test/
│           └── java/com/franklin/projeto/README.md
├── docs/
│   └── ARCHITECTURE.md
├── build.gradle
├── settings.gradle
├── gradle.properties
└── README.md
```

## Responsabilidades
- `ui/`: Activity e integração da interface Android.
- `game/`: ciclo do jogo e superfície de renderização.
- `game/render/`: câmera, shaders e desenho OpenGL.
- `game/world/`: futuro terreno, ambiente, entidades e colisões.
- `input/`: controles por toque e analógico virtual.
- `assets/`: modelos, texturas, áudio e dados de fases.
- `docs/`: documentação técnica.

## Estado atual
A estrutura está organizada, mas o jogo ainda é uma fundação técnica: o renderizador desenha um plano simples. Terreno real, mapa aberto, colisões, modelos, armas, inimigos, áudio e menus ainda serão implementados.

## Compilação
Importe o repositório como projeto Android Gradle no JStudio IDE, com Android SDK instalado, sincronize o Gradle e compile o módulo `app`. A configuração atual usa compile SDK 35 e mínimo Android 6.0 (API 23).
