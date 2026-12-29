# RAG local

Busca por palavras (SQLite FTS5, BM25) nos documentos de `rag/docs` e `contracts`. Não usa rede.

```bash
python3 rag/rag.py "como expor estado no ViewModel"   # buscar
python3 rag/rag.py --avaliar                          # medir
python3 rag/test_rag.py                               # testar
```

## Como a base é dividida

- Um trecho por seção (títulos de nível 1 a 3), com os títulos das seções de cima no começo.
- Linhas dentro de blocos cercados por crases ou til não são títulos.
- Seção maior que `MAX_CHARS` é dividida nas linhas vazias, nunca dentro de um bloco de código.
- Título sem texto próprio não vira trecho: ele já aparece nos das subseções.

## Medida

`avaliacao.json` tem 25 perguntas, cada uma com a seção certa (arquivo e título). Em 12 delas (`parafrase`), as
palavras são diferentes das do documento. As perguntas foram escritas antes da primeira medição e não mudaram depois.

Recall@k é a parte das perguntas com a seção certa entre os k primeiros trechos. O MRR considera os 10 primeiros, o
máximo que `search_docs` devolve.

| Versão | recall@1 | recall@5 | MRR |
|---|---|---|---|
| Antes (commit `2392489`) | 52% (13/25) | 76% (19/25) | 0,634 |
| **Depois: divisão corrigida e títulos de cima** (commit `74c2fc4`) | **56% (14/25)** | **76% (19/25)** | **0,658** |

Os números mudam quando os documentos mudam, mesmo sem mexer na busca: `python3 rag/rag.py --avaliar` mede a versão
atual. Para refazer o "antes", com os documentos e as perguntas da época (para o "depois", troque o commit):

```bash
git worktree add /tmp/rag-antes 2392489
python3 /tmp/rag-antes/rag/rag.py --avaliar
git worktree remove /tmp/rag-antes
```

## Melhorias testadas e descartadas

Cada uma foi medida sozinha sobre a versão "depois". Nenhuma melhorou a medida, então não estão no código.

| Melhoria | recall@1 | recall@5 | MRR |
|---|---|---|---|
| Ignorar "como", "que" e "para" | 56% | 72% | 0,656 |
| Ignorar uma lista maior de palavras comuns | 56% | 72% | 0,657 |
| Título em coluna própria, peso 1 ou 2 | 56% | 76% | 0,655 |
| Título em coluna própria, peso 3, 5 ou 8 | 52% | 76% | 0,635 |

Com 25 perguntas, cada uma vale 4 pontos: diferenças desse tamanho são indício, não prova.

## Limite conhecido

O recall@5 está abaixo da meta de 85%. Falham as mesmas 6 perguntas antes e depois:

| Pergunta | Seção esperada | Posição |
|---|---|---|
| Qual comando adb ativa o Keyout como Device Owner no emulador? | `device-owner.md` > Instalar e ativar | 9 |
| Dá para usar o programa no meu próprio telefone sem virar dono do dispositivo? | `keyout.md` > Modo alternativo | 10 |
| O que acontece se o filho adiantar o relógio para ganhar mais tempo? | `limites.md` > Data e hora | fora das 10 |
| O pai esqueceu o PIN, ainda há jeito de entrar? | `device-owner.md` > Senha do responsável | fora das 10 |
| Como traduzir os rótulos para outra língua? | `interface.md` > Padrões | fora das 10 |
| Posso deixar sábado e domingo sem restrição de horas? | `limites.md` > Critérios de aceite | 6 |

Cinco das seis usam palavras que não estão no documento, e a busca não conhece sinônimos. Ao consultar, use os termos
do projeto ("Device Owner", "senha", "data e hora").
