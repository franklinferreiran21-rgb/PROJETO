# Arquitetura — Tiro no Alvo

## Princípio de dependências

A interface Android apresenta estado e encaminha comandos. O Worker valida identidade, autorização e regras de negócio. O D1 persiste o estado. O renderizador não depende de autenticação nem de economia.

```text
Android
  ui/MainActivity
    ├── auth/AuthClient ─────── HTTPS ──────┐
    ├── auth/SessionStore                  │
    └── auth/EconomyClient ──── HTTPS ──────┤
                                           ▼
                                  Cloudflare Worker
                                    ├── autenticação
                                    ├── perfil
                                    ├── missões
                                    ├── carteira/loja
                                    └── validação de sessão
                                           │
                                           ▼
                                      Cloudflare D1

Jogo local: input → GameSurface → WorldRenderer (OpenGL ES 2.0)
```

## Camadas Android

- `ui/`: Activity, telas, lobby, carregamento e componentes visuais.
- `auth/`: chamadas de autenticação, sessão e cliente de economia. Apesar do nome histórico do pacote, EconomyClient é cliente de API, não autoridade de saldo.
- `game/`: superfície e ciclo de renderização.
- `game/render/`: desenho OpenGL e renderizador do mundo.
- `input/`: joystick e entrada por toque.
- `assets/`: imagens e recursos carregados em tempo de execução.
- `res/`: recursos Android compilados.
- `test/`: testes automatizados.

## Camadas Cloudflare

- `auth-worker.js`: roteamento HTTP, autenticação e endpoints do serviço.
- `migrations/`: evolução versionada do esquema D1.
- `ECONOMY.md`: regras de carteira, missão e compra.

## Regras de arquitetura

1. Não mover ou renomear pacotes sem atualizar declarações `package`, imports, Manifest e referências de build.
2. Não duplicar clientes HTTP nem criar uma segunda fonte local para saldo.
3. Dinheiro, diamantes, preços, inventário e recompensas são autoritativos no servidor.
4. Mudanças de banco devem ser novas migrações; não editar migrações já aplicadas em produção.
5. Operações econômicas precisam validar sessão, autorização, saldo e idempotência no servidor.
6. Separar simulação do jogo de desenho/renderização conforme novos sistemas forem implementados.

## Estado observado

O repositório contém Activity, cliente de autenticação/economia, armazenamento de sessão, superfície OpenGL, renderizador, joystick e recursos visuais. A presença de diretórios ou documentação de planejamento não significa que terreno, física, armas, inimigos ou multiplayer já estejam implementados.
