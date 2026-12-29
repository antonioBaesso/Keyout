# Limites de uso: medição, bloqueio e tempo extra

## Critérios de aceite
1. A lista mostra o ícone e o nome de cada app, sem o nome do pacote.
2. O responsável define o tempo máximo por dia de um app, de 1 a 1440 minutos, e pode alterar ou remover.
3. Ao atingir o limite, o app é suspenso e a tela de senha aparece por cima dele.
4. Tocar no app bloqueado mostra o aviso do Android e, ao fechá-lo, a tela de senha. A senha certa soma os minutos escolhidos, libera e abre o app.
5. Senha errada não libera e segue a mesma espera progressiva do desbloqueio.
6. O bloqueio continua depois de reiniciar. O uso e o tempo extra zeram à meia-noite, no horário local.
7. "Remover controle" reativa os apps e desfaz as políticas do monitoramento.
8. Na tela de bloqueio, "Continuar" e "Sair" são dois botões grandes, logo abaixo da escolha do tempo.
9. A lista de apps tem pesquisa pelo nome, sem diferenciar maiúsculas nem acentos.
10. O calendário mostra um gráfico de barras com o tempo de cada dia do mês, e uma barra por app no dia escolhido.
11. Cada dia da semana pode ter o seu tempo, por app, ou ficar livre: por exemplo, 2 h na segunda e na quarta, 1 h
    na terça e na quinta, 3 h na sexta e livre no fim de semana. O tempo vale até a meia-noite e não acumula. Em
    dia livre o app não bloqueia, mesmo sem o acesso ao uso, e o tempo não conta para o limite. O calendário
    continua mostrando o uso real.
12. A configuração abre pelo botão do cartão ou tocando no ícone ou no nome do app.
13. Sem Device Owner, o responsável pode ativar a proteção básica. Um app sem tempo, ou suspenso por ele, é coberto pela
    tela de senha sempre que for aberto, inclusive depois de reiniciar. Desativar pede a senha e desliga tudo.
14. A proteção básica avisa na tela o que não impede e quais permissões faltam. Ela nunca volta sozinha depois de o
    Device Owner ser removido.
15. O cartão mostra quanto do total de hoje é tempo extra. Mudar o tempo de hoje descarta esse extra: o novo valor é o
    total do dia. Mudar só outros dias não mexe nele.
16. Com Device Owner, não dá para criar usuário, trocar para outro ou para o convidado, nem ligar em modo seguro, mesmo
    sem limites. "Remover controle" libera tudo.

## Como funciona
- `MonitorService` (serviço em primeiro plano, tipo `systemExempted`, permitido ao Device Owner) chama
  `LimitEnforcer.check()` só com a tela ligada. O intervalo depende do tempo que falta.
- O uso é calculado dos eventos do `UsageStatsManager` desde a meia-noite, então não depende de o serviço
  ter ficado vivo. O total por dia e por app é gravado no Room, junto com o instante até onde foi somado.
- Se a hora do aparelho muda, a contagem segue do total já somado. Reler os eventos do dia devolveria
  tempo, porque o Android os desloca junto com a hora.
- Sem alarme exato nem WorkManager, ao contrário do previsto na especificação: o limite só acaba com a tela
  ligada, quando o serviço já está conferindo. O serviço volta ao ligar o aparelho, ao atualizar e ao abrir o
  Keyout, e o Android o recria se o processo cair. Os apps já bloqueados continuam bloqueados sem ele.
- Configurações não pode ser limitada: é ela que mostra o aviso de app bloqueado e devolve o acesso ao uso.
- O bloqueio é `setPackagesSuspended`. A tela de senha (`BlockActivity`) é só a forma de pedir mais tempo.
- O Android mostra um aviso próprio ao tocar em app suspenso e não informa qual app foi. O serviço percebe
  o aviso pelo nome da classe (`ActionDisabledByAdminDialog`, visto na API 37; não é API pública) e abre a
  `BlockActivity` só depois que ele é fechado. Não há API pública para tirar esse aviso
  nem para mudar o título dele; só o texto abaixo do título é nosso (`setShortSupportMessage`).
  Ele é o mesmo de qualquer bloqueio do administrador: fechá-lo em "Data e hora" ou em um app suspenso
  manualmente também abre a tela de senha se houver app bloqueado por tempo. Com mais de um app bloqueado, ela pergunta qual. Se o aviso não for reconhecido em outro
  fabricante, o caminho é a notificação do Keyout.
- `PolicyLock` impede que o serviço suspenda um app de novo durante a saída de emergência.

## Proteção básica (sem Device Owner)
- `ControlMode` diz o modo em vigor. O Device Owner tem prioridade. As regras de `LimitEnforcer` são as mesmas: no
  modo básico, `setSuspended` só guarda a lista de apps a cobrir (`BasicProtection`).
- O serviço vê pelos eventos de uso qual app está em primeiro plano e abre a `BlockActivity` por cima. Abrir uma tela
  a partir do segundo plano é permitido a quem tem a permissão de sobreposição (`SYSTEM_ALERT_WINDOW`):
  https://developer.android.com/guide/components/activities/background-starts
- O serviço usa o tipo `specialUse`, porque `systemExempted` é reservado ao Device Owner.
- Sem o acesso ao uso ou sem a sobreposição, nada é bloqueado. O app mostra o aviso, mas não diz que bloqueou.
- O launcher e o telefone padrão são conferidos a cada leitura: um app já bloqueado que vire o padrão deixa de ser coberto.
- Janela flutuante (picture-in-picture): a `BlockActivity` abre com `FLAG_ACTIVITY_NO_USER_ACTION`, para o app coberto
  não virar uma. Se ele já estiver em uma, o serviço o abre em tela cheia, o que desfaz a janela, e o cobre em seguida.
  Ela também toma o foco de áudio, para vídeo e música do app pausarem.
- Em tela dividida, a `BlockActivity` leva à tela inicial, para o app bloqueado não ficar em uso ao lado dela.
- Ao ativar o Device Owner, os apps suspensos à mão passam a ser suspensos pelo Android (`adoptBasic`).
- Não impede: desinstalar, forçar a parada, tirar as permissões nem mudar a data.

## Acesso ao uso
É uma permissão especial, que o responsável ativa nas configurações; o Device Owner não consegue concedê-la.
Se for desligada com o Device Owner ativo, os apps com limite ficam bloqueados até ela voltar. No emulador:
```bash
adb shell appops set br.com.antoniobaesso.keyout GET_USAGE_STATS allow
```

## Data e hora
Mudar a data para o dia seguinte zeraria os limites. Por isso, com Device Owner e enquanto houver algum limite, o Keyout ativa
`DISALLOW_CONFIG_DATE_TIME`: ninguém altera data, hora nem fuso nas configurações, nem o responsável. Para
corrigir a hora, remova os limites ou o controle. A hora automática não é ligada pelo Keyout.
