---
name: novo-servico
description: Use ao criar um microsserviço ou mudar o contrato entre app e backend.
---
1. Escreva primeiro `contracts/<nome>.yaml` (OpenAPI 3.1), com os erros.
2. Crie `backend/services/<nome>` em Ktor: rotas, serviço, repositório e testes.
3. Cada serviço tem o próprio banco. Nunca leia o banco de outro serviço.
4. Adicione Dockerfile, healthcheck `/health`, entrada no Docker Compose e rota no gateway.
5. Mudança incompatível exige nova versão da rota (`/v2`), pois apps antigos continuam instalados.
