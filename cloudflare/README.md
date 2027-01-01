# Autenticação Cloudflare

## Recursos implantados

- Worker: `tironoalvo-auth`
- URL: `https://tironoalvo-auth.franklinferreiran21.workers.dev`
- Banco D1: `tironoalvo-auth`
- Binding: `AUTH_DB`

## Rotas

| Método | Rota | Uso |
|---|---|---|
| GET | `/health` | Verificar disponibilidade |
| POST | `/register` | Criar conta e iniciar sessão |
| POST | `/login` | Autenticar |
| GET | `/me` | Consultar usuário e nick do jogador autenticado |
| POST | `/profile/nick` | Definir o nick do jogador (sessão Bearer obrigatória) |
| POST | `/logout` | Revogar sessão |

O corpo de cadastro/login é JSON com `username` e `password`. O cadastro exige usuário de 3 a 24 caracteres (`A-Z`, `a-z`, `0-9`, `_`) e senha com no mínimo 10 caracteres. A API retorna um token Bearer aleatório. Para rotas autenticadas, enviar `Authorization: Bearer <token>`.

## Segurança implementada

- HTTPS por meio de Workers.
- Hash de senha PBKDF2-HMAC-SHA-256 com 100.000 iterações (limite máximo documentado do Web Crypto no Workers) e salt aleatório individual.
- Comparação de hash em tempo constante.
- Tokens de sessão aleatórios de 256 bits; somente SHA-256 do token é armazenado no D1.
- Sessões expiram em 30 dias e sessões expiradas são removidas no login.
- Limites de tentativas por IP e nome de usuário (15 tentativas por IP e 8 por usuário em janela de 15 minutos).
- Limpeza de buckets antigos de rate limit.
- Respostas sem cache e logs sem credenciais.
- Token do Android criptografado com AES-GCM usando chave protegida pelo Android Keystore.
- Backup Android desativado no Manifest.

## Limitações atuais

- Não há recuperação de senha, verificação de e-mail ou MFA; isso exige definir um canal de contato e um fluxo de recuperação.
- O Android valida o token salvo com `GET /me` ao iniciar e restaura a sessão quando ela ainda é válida.
- Não há certificado pinning; o transporte usa HTTPS e a validação padrão de certificados do Android.
- Limites no D1 são proteção básica de aplicação, não substituem um serviço gerenciado de rate limiting em escala.
- O Worker foi implantado pela API Cloudflare. A execução funcional ponta a ponta ainda precisa ser testada em um aparelho/JStudio.

## Banco

As migrações `migrations/0001_auth.sql`, `migrations/0002_google_auth.sql` e `migrations/0003_player_nick.sql` representam a estrutura do banco. A migração `0003_player_nick.sql` adiciona `player_nick` e um índice único com comparação sensível a maiúsculas/minúsculas. Ela já foi aplicada no D1 de produção.

## Nick do jogador

- Após autenticar com Google, o app consulta `GET /me`. Se `player_nick` estiver vazio, exige a escolha de um nick antes de liberar o jogo.
- `POST /profile/nick` recebe `{ "nickname": "..." }` e exige uma sessão Bearer válida.
- Regra: 3 a 16 caracteres, apenas letras ASCII, números e `_`.
- O índice único do D1 usa `COLLATE BINARY`: `Franklin` e `franklin` são nomes diferentes; a mesma grafia exata não pode ser cadastrada duas vezes.
- O nick é definido uma vez por conta; o servidor rejeita tentativas posteriores de alteração.
