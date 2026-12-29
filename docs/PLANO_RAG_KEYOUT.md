# Plano: corrigir e medir o RAG do Keyout

Leia antes `CLAUDE.md`. Faça tudo na branch atual, sem push nem merge. Não mexa no app Android.

## Problema

`rag/rag.py` divide os documentos com `^(?=#{1,3} )`. Comentários de shell dentro de blocos de código, como
`# 3. Com o Keyout como Device Owner...` em `rag/docs/device-owner.md`, são tratados como títulos, e o roteiro adb vira
pedaços soltos.

## Fazer

1. Escrever primeiro um teste que falha por causa desse defeito, em `rag/test_rag.py`, com `unittest`.
2. Corrigir a divisão: linhas dentro de blocos cercados por crases ou til não são títulos, e um bloco de código não é
   partido ao meio. Se um bloco sozinho passar de `MAX_CHARS`, mantenha-o inteiro.
3. Levar junto o título da seção de cima, para um trecho isolado continuar compreensível.
4. Criar `rag/avaliacao.json` com 25 perguntas em português e a seção certa de cada uma. Pelo menos 10 devem usar palavras
   diferentes das do documento, como "impedir que a criança remova o aplicativo" para desinstalação.
   Identifique a seção por arquivo e título, para o gabarito sobreviver à nova divisão.
5. Criar `python3 rag/rag.py --avaliar`, que mostra recall@1, recall@5, MRR e as perguntas que falharam.
6. Medir antes e depois da correção, com as mesmas perguntas. Registrar os dois resultados em `rag/README.md`.
7. Testar melhorias simples, uma por vez: ignorar palavras comuns ("como", "que", "para") e dar mais peso ao título.
   Manter só as que melhorarem a medida.

## Não fazer

- Embeddings, banco vetorial ou serviço externo. A base tem cerca de 2.900 palavras, e o projeto é local.
  Se o recall@5 final ficar abaixo de 85%, apenas registre isso e as perguntas que falharam.
- Mudar o nome ou os parâmetros da ferramenta `search_docs`.
- Ajustar perguntas do gabarito para a nota subir.

## Aceite

- `python3 rag/test_rag.py` e `python3 harness/test_harness.py` verdes.
- `./harness/verify.sh` verde.
- `rag/README.md` com antes e depois, e o comando que gera os números.
- `git status` limpo, com commits pequenos.

No fim, responda com os números de antes e depois, os comandos rodados e o que ficou pendente.
