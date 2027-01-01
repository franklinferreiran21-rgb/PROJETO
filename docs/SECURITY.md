# Segurança — Tiro no Alvo

## Modelo de confiança

O APK é controlado pelo jogador e pode ser inspecionado ou modificado. Portanto, nenhuma regra econômica ou decisão de autorização pode depender exclusivamente de validações Java.

## Controles documentados no backend

- HTTPS entre Android e Cloudflare Worker.
- Sessões Bearer verificadas no servidor.
- Senhas armazenadas como hash com salt individual, não em texto puro.
- Tokens de sessão aleatórios; o banco armazena o hash do token.
- Expiração e revogação de sessões.
- Limites de tentativas de autenticação descritos em `cloudflare/README.md`.
- Carteira, missão e compra validadas no servidor.
- Preços carregados do catálogo D1, não aceitos do Android.
- Operações econômicas com proteção contra repetição conforme documentação de economia.

## Regras obrigatórias para novas funcionalidades

1. Validar a sessão no Worker em toda operação protegida.
2. Validar propriedade do recurso no servidor.
3. Validar preço, recompensa, quantidade e moeda no servidor.
4. Usar operações atômicas no banco para débito/crédito e registro.
5. Usar idempotência em ações que não podem se repetir.
6. Rejeitar saldo negativo, valores fora do intervalo e identificadores desconhecidos.
7. Não incluir segredos de produção no código Android ou no Git.
8. Não confiar em flags de administrador enviadas pelo cliente.

## Limitações e verificações pendentes

Esta documentação não substitui auditoria do código nem teste de invasão. Não foi executado aqui um teste ponta a ponta no dispositivo. Certificado pinning, recuperação de conta, MFA e controles avançados contra abuso precisam de avaliação própria antes de serem considerados existentes. O bootloader desbloqueado do dispositivo de teste também impede tratar verificações locais como garantia de integridade.

## Resposta a incidentes

Se um token for exposto, revogar a sessão correspondente. Se uma chave/segredo for enviado ao Git, removê-lo do código não basta: rotacionar o segredo no provedor e revisar o histórico do repositório.
