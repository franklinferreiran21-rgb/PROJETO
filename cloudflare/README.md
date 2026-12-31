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
| GET | `/me` | Consultar usuário da sessão |
| POST | `/logout` | Revogar sessão |

O corpo de cadastro/login é JSON com `username` e `password`. O cadastro exige usuário de 3 a 24 caracteres (`a-z`, `0-9`, `_`) e senha com no mínimo 10 caracteres. A API retorna um token Bearer aleatório. Para rotas autenticadas, enviar `Authorization: Bearer <token>`.

## Segurança implementada

- HTTPS por meio de Workers.
- Hash de senha PBKDF2-HMAC-SHA-256 com 310.000 iterações e salt aleatório individual.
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
- O token é guardado no Android, mas o aplicativo ainda não restaura a sessão automaticamente nem chama `/me` ao abrir.
- Não há certificado pinning; o transporte usa HTTPS e a validação padrão de certificados do Android.
- Limites no D1 são proteção básica de aplicação, não substituem um serviço gerenciado de rate limiting em escala.
- O Worker foi implantado pela API Cloudflare. A execução funcional ponta a ponta ainda precisa ser testada em um aparelho/JStudio.

## Banco

A migração inicial está em `migrations/0001_auth.sql`. Ela já foi aplicada no D1 de produção. Não execute novamente sem necessidade; os índices usam IF NOT EXISTS apenas para permitir recriação segura dos índices.
