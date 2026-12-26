# Device Owner: instalar, remover e testar

Use só em emulador, sem contas. Nenhuma restrição DISALLOW_* é ativada nesta etapa.
O build de debug é `testOnly`, por isso a instalação exige `-t`.

## Instalar e ativar
```bash
./gradlew assembleDebug
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver
```

## Remover o Device Owner
Caminho normal: no app, "Remover controle". Ele reativa os apps, libera a desinstalação e só então remove.

Plano B, só no build de debug (`testOnly`):
```bash
adb shell dpm remove-active-admin br.com.antoniobaesso.keyout/.AdminReceiver
adb uninstall br.com.antoniobaesso.keyout
```
**Atenção:** o plano B não reativa os apps suspensos, e eles continuam suspensos mesmo depois de
desinstalar o Keyout (visto no emulador, API 37). Para recuperar, instale e ative o Keyout de novo
e use "Remover controle". Não conte com o plano B no build de release.

## Roteiro adb dos critérios da etapa 1
Exemplo com o Chrome. Comece com o APK instalado e sem Device Owner.
```bash
PKG=br.com.antoniobaesso.keyout; APP=com.android.chrome
# 1. A tela mostra o comando; depois de ativar, "Verificar novamente" mostra o Device Owner
adb shell am start -n $PKG/.MainActivity
adb shell dpm set-device-owner $PKG/.AdminReceiver
adb shell dpm list-owners
# 2. No app, toque em "Suspender" no Chrome: aparece o aviso do administrador, não o Chrome
adb shell dumpsys package $APP | grep "User 0:"          # suspended=true
adb shell monkey -p $APP -c android.intent.category.LAUNCHER 1
#    Toque em "Reativar" e repita: suspended=false e o Chrome abre
# 3. Ligue "Bloquear desinstalação do Keyout"
adb uninstall $PKG                                       # Failure [DELETE_FAILED_DEVICE_POLICY_MANAGER]
# 4. Suspenda o Chrome, toque em "Remover controle" e confirme
adb shell dpm list-owners                                # sem o Keyout
adb shell dumpsys package $APP | grep "User 0:"          # suspended=false
# 5. Desinstalação liberada
adb uninstall $PKG                                       # Success
```
