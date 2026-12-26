---
name: testar-emulador
description: Roteiro adb para testar o Device Owner do Keyout no emulador.
disable-model-invocation: true
---
Só em emulador, sem contas. O hook `harness/pre_tool.py` bloqueia o adb em qualquer outro aparelho.
Execute um passo por vez, compare com o resultado esperado e relate o que apareceu de fato.
Os toques na tela podem ser feitos pelo usuário ou com `uiautomator dump` e `input tap`.

As variáveis não passam de um comando para o outro: repita esta linha no início de cada um.
```bash
ADB=~/Android/Sdk/platform-tools/adb; S=emulator-5554; PKG=br.com.antoniobaesso.keyout; APP=com.android.chrome
```

## 1. Preparar
```bash
$ADB devices                                             # confirme o serial do emulador
./gradlew assembleDebug
$ADB -s $S install -r -t app/build/outputs/apk/debug/app-debug.apk   # debug é testOnly: exige -t
$ADB -s $S shell am start -n $PKG/.MainActivity          # a tela mostra o comando de ativação
```

## 2. Ativar o Device Owner
```bash
$ADB -s $S shell dpm set-device-owner $PKG/.AdminReceiver
$ADB -s $S shell dpm list-owners                         # lista o Keyout
```
"Verificar novamente" passa a mostrar o Device Owner.

## 3. Suspender e reativar
Toque em "Suspender" no Chrome.
```bash
$ADB -s $S shell dumpsys package $APP | grep "User 0:"   # suspended=true
$ADB -s $S shell monkey -p $APP -c android.intent.category.LAUNCHER 1   # aviso do administrador
```
Toque em "Reativar" e repita: `suspended=false` e o Chrome abre.

## 4. Bloquear a desinstalação
Ligue "Bloquear desinstalação do Keyout".
```bash
$ADB -s $S uninstall $PKG                                # Failure [DELETE_FAILED_DEVICE_POLICY_MANAGER]
```

## 5. Saída de emergência
Suspenda o Chrome de novo, toque em "Remover controle" e confirme.
```bash
$ADB -s $S shell dpm list-owners                         # sem o Keyout
$ADB -s $S shell dumpsys package $APP | grep "User 0:"   # suspended=false
$ADB -s $S uninstall $PKG                                # Success
```

## Se algo travar
Plano B, só no build de debug. Ele não reativa os apps suspensos: para isso, instale e ative o
Keyout de novo e use "Remover controle".
```bash
$ADB -s $S shell dpm remove-active-admin $PKG/.AdminReceiver
$ADB -s $S uninstall $PKG
```
