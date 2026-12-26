# Projeto: Keyout, app Android de controle parental (MVVM, 100% local)

Especificação do produto: `rag/docs/keyout.md`. Leia antes de planejar uma funcionalidade
e siga a "Ordem de desenvolvimento" dela.

## Regra de ouro
Antes de escrever código que use API do Android, Compose ou Gradle, consulte a ferramenta
`search_docs` (servidor MCP `rag`). Se a base não cobrir o assunto, diga isso e confira a
documentação oficial. Não invente versões nem assinaturas.

## Stack
- Kotlin, Jetpack Compose, MVVM, Hilt, Coroutines/Flow, Room
- compileSdk 37.1, targetSdk 37 (Android 17)
- Device Owner (`DevicePolicyManager`) para bloquear apps e impedir a desinstalação
- applicationId `br.com.antoniobaesso.keyout`, minSdk 30
- Sem backend e sem rede nesta versão

## Estrutura
O projeto Gradle fica na raiz, com um único módulo, `:app`. Pacotes em
`app/src/main/java/br/com/antoniobaesso/keyout/`:

    (raiz do pacote)              Application, MainActivity, navegação, AdminReceiver
    di/                           módulos Hilt
    core/ui                       tema e componentes compartilhados
    feature/<nome>/{ui,domain,data}

Dependências: `ui -> domain <- data`. `domain` é Kotlin puro (`harness/check_arch.py` verifica).

## Fluxo para cada funcionalidade
1. Escrever o critério de aceite
2. Implementar a feature e seus testes (skill `nova-feature`)
3. Rodar `./harness/verify.sh` e só então declarar concluído
4. Pedir revisão ao subagente `revisor-arquitetura`

## Segurança do aparelho
- Testar Device Owner só em emulador ou aparelho de teste
- Não ativar `DISALLOW_FACTORY_RESET` durante o desenvolvimento
- A saída de emergência (desfazer as políticas e remover o Device Owner) vem antes de qualquer restrição
- Nunca bloquear chamadas de emergência, telefone, launcher nem o próprio Keyout

## Proibido
- Apagar ou desativar testes para o build passar
- Usar AccessibilityService
- Segredos no código
