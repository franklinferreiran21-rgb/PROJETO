# Economia server-side — Tiro no Alvo

## Fonte de verdade
Os saldos e as operações ficam no Cloudflare D1. O Android nunca define preço, recompensa ou saldo e não deve gravar dinheiro/diamantes em SharedPreferences.

## Regras iniciais
- Carteira criada com dinheiro = 0 e diamantes = 0.
- Missão `create_account`: “Crie sua conta”, progresso 0/1 até resgatar, recompensa fixa de 5.000 de dinheiro.
- A missão só pode ser resgatada uma vez por usuário. O resgate, a atualização da carteira e o lançamento no extrato são feitos em lote atômico no D1.

## Rotas autenticadas
Todas exigem `Authorization: Bearer <session_token>`, validado contra a tabela `sessions` em cada chamada.

- `GET /wallet`: retorna `money` e `diamonds`.
- `GET /missions`: retorna progresso e estado de resgate das missões.
- `POST /missions/claim`: corpo `{"mission_id":"create_account"}`; concede a recompensa apenas uma vez.
- `POST /shop/purchase`: corpo `{"item_id":"<id>" }` e cabeçalho `Idempotency-Key: <uuid-v4>`; preço e moeda são lidos exclusivamente de `shop_items`.

## Compras
O catálogo `shop_items` é deliberadamente administrado no servidor. Não existe preço recebido do Android. Antes de habilitar uma loja, cadastre os IDs, moedas e preços aprovados nessa tabela. A compra debita o saldo, registra a transação e adiciona o item ao inventário no mesmo lote atômico. Repetir a mesma solicitação com a mesma chave de idempotência não gera uma segunda cobrança.

## Migração
`cloudflare/migrations/0003_wallet_missions_shop.sql` cria carteiras, extrato, resgates, catálogo, compras e inventário. As carteiras dos usuários já existentes foram inicializadas com saldo zero.

## Cliente Android
`EconomyClient` fornece chamadas autenticadas para carteira, missões, resgate e compra. Para repetir uma compra após timeout, reutilize a mesma chave de idempotência.
