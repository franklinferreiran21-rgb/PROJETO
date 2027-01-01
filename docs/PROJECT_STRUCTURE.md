# Guia de estrutura do projeto

Este documento registra a organização real do repositório e a convenção para crescimento. Não renomeie o pacote Java existente em uma reorganização apenas documental.

## Pacote Android atual

Raiz Java ativa: `app/src/main/java/com/Tironoalvo/game/`.

| Pasta/arquivo | Responsabilidade |
|---|---|
| `ui/MainActivity.java` | Activity principal, lobby e coordenação da interface |
| `ui/AwmLoadingView.java` | Visualização de carregamento |
| `ui/FireParticlesView.java` | Efeito visual de partículas |
| `auth/AuthClient.java` | Requisições de autenticação |
| `auth/SessionStore.java` | Persistência protegida da sessão |
| `auth/EconomyClient.java` | Cliente HTTP de carteira, missões e compras |
| `game/GameSurface.java` | Superfície de renderização do jogo |
| `game/render/WorldRenderer.java` | Renderização OpenGL |
| `input/JoystickView.java` | Entrada de movimento por toque |

## Destino recomendado para novos sistemas

Criar novas pastas somente quando houver classes reais que justifiquem a separação:

- `game/world/`: terreno, mapa, entidades e ambiente.
- `game/physics/`: colisões e movimento físico.
- `game/weapons/`: estado e comportamento de armas.
- `game/entities/`: jogadores, NPCs e objetos interativos.
- `inventory/`: apresentação e interação do inventário; propriedade e validação de itens comprados continuam no backend.
- `network/`: apenas transporte genérico se surgir necessidade compartilhada; não duplicar AuthClient/EconomyClient.

## Recursos

- `src/main/assets/`: arquivos carregados diretamente pelo jogo (texturas, imagens, áudio, modelos).
- `src/main/res/`: recursos Android como drawables e configurações.
- Evitar duplicar o mesmo recurso nas duas pastas.
- Preferir formatos comprimidos e dimensões adequadas a dispositivos móveis.

## Convenções

- Um arquivo Java por classe pública.
- Nome de classe em PascalCase; métodos e variáveis em camelCase.
- Uma responsabilidade principal por classe.
- Não guardar segredos, tokens ou chaves privadas no repositório.
- Documentar APIs e alterações de banco junto com a implementação.
- Antes de mover arquivos, compilar o app e verificar Manifest, imports e referências.
