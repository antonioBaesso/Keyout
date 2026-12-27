# Como contribuir

1. Faça um fork do repositório (ou crie uma branch, se tiver acesso de escrita).
2. Crie uma branch a partir da `main`: `git switch -c minha-mudanca`.
3. Faça a mudança, mantendo o PR pequeno e com um único objetivo.
4. Rode a mesma verificação do CI:

   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease
   ```

5. Envie a branch e abra um pull request para a `main`, preenchendo o modelo.

O CI roda em todo pull request e também executa os testes instrumentados em um emulador. Para mudanças grandes, abra uma issue antes para combinar a abordagem.

Não inclua `local.properties`, keystores, chaves ou senhas nos commits.
