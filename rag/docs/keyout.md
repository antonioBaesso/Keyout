# Keyout

## Objetivo
App Android de controle parental. O responsável gerencia o celular da criança: define limites
de uso por app, bloqueia o app quando o tempo acaba e consulta o histórico. A criança não
pode configurar, parar nem desinstalar o Keyout.

## Funcionalidades
1. Senha do responsável para abrir o app (pedida sempre que ele volta ao primeiro plano,
   exceto na volta, em até 1 minuto, de uma tela de configurações aberta pelo próprio Keyout).
2. Escolher apps e definir o limite diário de cada um.
3. Monitorar o tempo de uso e salvar por dia e por app.
4. Calendário mostrando, em cada dia, quais apps foram usados e por quanto tempo.
5. Tela de bloqueio quando o limite acaba, com senha para adicionar tempo.
6. Bloqueio de desinstalação.

## Modo de gerenciamento: Device Owner
- O Keyout é o proprietário do dispositivo (DevicePolicyManager).
- Bloquear apps: setPackagesSuspended.
- Impedir desinstalação: setUninstallBlocked.
- Impedir parar o app ou limpar dados: setUserControlDisabledPackages.
- Restrições: DISALLOW_SAFE_BOOT, DISALLOW_ADD_USER, DISALLOW_USER_SWITCH, DISALLOW_FACTORY_RESET,
  DISALLOW_CONFIG_DATE_TIME e hora automática ligada.
- Instalação: aparelho sem contas (ou recém-restaurado), via
  `adb shell dpm set-device-owner <pacote>/.AdminReceiver`.
- Obrigatório: opção protegida por senha para o responsável remover o Device Owner
  (clearDeviceOwnerApp) e desinstalar. Implementar antes de ativar as restrições.
- Durante o desenvolvimento, não ativar DISALLOW_FACTORY_RESET e usar aparelho de teste
  ou emulador.

## Modo alternativo: proteção básica, sem Device Owner
- Para o celular pessoal ou para experimentar. O Keyout cobre o app bloqueado com a tela de senha.
- Exige acesso ao uso e sobreposição a outros apps. Não impede desinstalar nem parar o Keyout, e a tela diz isso.
- Detalhes em `limites.md`.

## Execução em segundo plano
- Com o aparelho desligado nada executa; ao ligar, restaurar tudo (BOOT_COMPLETED).
- Serviço em primeiro plano com notificação visível para medir o uso.
- Coroutines para o trabalho dentro do serviço. Elas não mantêm o processo vivo sozinhas.
- AlarmManager (alarme exato) para fim de limite e virada do dia.
- WorkManager para conferir periodicamente se o serviço está ativo.
- Economia de energia: verificar com mais frequência só com a tela ligada; parar com a tela desligada.
- Testar com Doze e economia de bateria do fabricante.

## Arquitetura
MVVM, Jetpack Compose, Room, Hilt. Primeira versão 100% local, sem backend.
Não usar AccessibilityService.

## Regras
- Limite diário zerado à meia-noite no horário local.
- Tempo extra vale só no dia em que foi concedido.
- Senha guardada como hash com salt (PBKDF2); tentativas erradas geram espera progressiva.
- Prever recuperação de senha para o responsável (código gerado na configuração).
- Nunca bloquear chamadas de emergência, telefone, launcher nem o próprio Keyout.
- O monitoramento é visível para quem usa o aparelho.

## Dados (rascunho)
- AppLimit: packageName, limiteMinutos, ativo
- DailyUsage: data, packageName, tempoUsadoMs
- ExtraTime: data, packageName, minutos

## Ordem de desenvolvimento
1. Device Owner no emulador: suspender um app e bloquear a desinstalação, com saída de emergência.
2. Senha do responsável.
3. Medição de uso e serviço em segundo plano.
4. Limites por app, tela de bloqueio e tempo extra.
5. Histórico e calendário.

## Verificar antes de distribuir
Publicar um app Device Owner no Google Play é muito restrito. Confirmar a forma de
distribuição; para uso próprio, instalar direto via adb.
