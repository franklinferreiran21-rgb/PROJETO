# Projeto FPS 3D

Base inicial de um jogo Android nativo em Java, pensado para edição e compilação no JStudio IDE.

## Conceito inicial
- Jogo de tiro em primeira pessoa (FPS).
- Câmera em primeira pessoa.
- Cenário 3D aberto como ponto de partida.
- Controle analógico virtual no lado esquerdo.
- Arrastar o lado direito da tela para olhar ao redor.

## Tecnologias
- Java nativo para Android.
- Android `GLSurfaceView` com OpenGL ES 2.0.
- Projeto Android com Gradle.

## Estrutura
- `MainActivity.java`: tela principal e entrada por toque.
- `GameSurface.java`: superfície OpenGL.
- `WorldRenderer.java`: renderização inicial e movimento da câmera.
- `JoystickView.java`: analógico virtual.

## Estado atual
Esta é somente a fundação técnica. O terreno ainda é um plano simples; mapa aberto completo, colisões, modelos 3D, armas, inimigos, áudio e menus serão etapas posteriores.

## Compilação
Abra/import o projeto como projeto Android Gradle no JStudio IDE, com Android SDK instalado. Use a sincronização Gradle e compile o módulo `app`. Configuração inicial: compile SDK 35, mínimo Android 6.0 (API 23).
