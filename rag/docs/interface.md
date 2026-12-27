# Interface

## Onde fica cada funcionalidade
- **Apps:** uso de hoje, total de apps com limite e suspensos, pesquisa, filtros (todos, com limite, suspensos)
  e um cartão por app, em lista vertical e não em grade. Os filtros ficam presos no topo e a pesquisa
  flutua acima da barra de abas, sempre visível, com a lista passando por trás.
- **Calendário:** mês, gráfico do tempo por dia e apps do dia escolhido, um cartão abaixo do outro.
- **Configurações:** escolha da proteção (básica ou completa), permissões, proteção em vigor, troca de senha e remoção do controle.
- **Senha e tela de bloqueio:** mesmas cores e fonte. A de bloqueio não tem a barra da marca, para os botões
  caberem acima do teclado.

## Padrões
- Textos: inglês em `values/strings.xml`, o padrão, e português em `values-pt/strings.xml`. Todo texto novo entra nos
  dois. No Android 13 ou superior, o idioma do Keyout pode ser escolhido nas configurações do aparelho.
- Cartão de app com limite: laranja-claro dentro do limite e vermelho-claro quando o tempo acaba. A cor surge aos
  poucos no topo e se desfaz até a base (`AppCard(tint)`, tons em `LimitTints`).
- O verde-limão `#DDFB7F` (`HeroColors.action`) marca o corpo do cadeado (a argola é branca), "Ver histórico" e a borda da pesquisa em uso.
- Botões e chips das telas são os de `core/ui/Buttons.kt`, que encolhem de leve ao toque.
- As abas deslizam para o lado ao trocar. Já ao bloquear o Keyout, o conteúdo some na hora, sem transição de saída.
- Ícone: cadeado verde-limão com uma chave no lugar da fechadura, sobre o roxo do cartão de destaque. A versão de
  uma cor (`ic_launcher_monochrome`) serve aos ícones temáticos, e `ic_brand` aparece na barra do app.
- Cores e fonte em `core/ui/KeyoutTheme.kt`, com tema claro e escuro. Cartões, etiquetas e títulos em
  `core/ui/Components.kt`.
- Fonte Manrope embutida (licença OFL em `assets/licenses`), porque o app não usa rede.
- "Suspensos" soma os suspensos manualmente e os bloqueados por tempo.
