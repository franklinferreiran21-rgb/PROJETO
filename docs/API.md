# API — Tiro no Alvo

Base URL: `https://tironoalvo-auth.franklinferreiran21.workers.dev`

As rotas abaixo são as registradas na documentação do Worker. Confirme o código atual em `cloudflare/auth-worker.js` antes de alterar contratos.

## Autenticação e perfil

| Método | Rota | Finalidade |
|---|---|---|
| GET | `/health` | Verificação de disponibilidade |
| POST | `/register` | Cadastro e início de sessão |
| POST | `/login` | Login |
| GET | `/me` | Perfil da sessão atual |
| POST | `/profile/nick` | Definir nick, sujeito às regras do servidor |
| POST | `/logout` | Revogar sessão |

Cadastro/login usam JSON com `username` e `password`. Rotas autenticadas recebem `Authorization: Bearer <session_token>`.

## Economia

| Método | Rota | Finalidade |
|---|---|---|
| GET | `/wallet` | Consultar dinheiro e diamantes |
| GET | `/missions` | Consultar progresso e estado das missões |
| POST | `/missions/claim` | Resgatar uma missão elegível |
| POST | `/shop/purchase` | Comprar item cadastrado no catálogo do servidor |

Regras, payloads e idempotência da economia estão em [../cloudflare/ECONOMY.md](../cloudflare/ECONOMY.md).

## Regras para clientes

- Nunca enviar saldo final, preço ou recompensa como valor confiável.
- Enviar somente identificadores de ação/item e a autenticação exigida.
- Tratar respostas do servidor como fonte de verdade.
- Em timeout de compra, repetir com a mesma chave de idempotência.
- Não registrar tokens, senhas ou cabeçalhos de autorização em logs.
