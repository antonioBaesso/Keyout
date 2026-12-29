# Device Owner: instalar, remover e testar

Use só em emulador, sem contas. Restrições DISALLOW_* em vigor: a de data e hora, só enquanto houver limites
(veja `limites.md`), e as de outros usuários e modo seguro, sempre que o Keyout for o Device Owner.
O build de debug é `testOnly`, por isso a instalação exige `-t`.

## Instalar e ativar
```bash
./gradlew assembleDebug
adb install -t app/build/outputs/apk/debug/app-debug.apk
adb shell dpm set-device-owner br.com.antoniobaesso.keyout/.AdminReceiver
```

## Remover o Device Owner
Caminho normal: no app, "Remover controle", que pede a senha do responsável. Ele reativa os apps, libera a desinstalação e só então remove.
No fim, oferece desinstalar o Keyout.

O Android recusa desinstalar qualquer Device Owner, por isso não há opção para bloquear a desinstalação: a aba
Configurações só explica que é preciso remover o controle antes.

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
Desde a etapa 2, o app só mostra os controles depois de criar ou informar a senha.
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
# 3. Com o Keyout como Device Owner, a desinstalação é recusada
adb uninstall $PKG                                       # Failure [DELETE_FAILED_DEVICE_POLICY_MANAGER]
# 4. Suspenda o Chrome, toque em "Remover controle" e confirme
adb shell dpm list-owners                                # sem o Keyout
adb shell dumpsys package $APP | grep "User 0:"          # suspended=false
# 5. Desinstalação liberada
adb uninstall $PKG                                       # Success
```

## Teste instrumentado (só em emulador, com o Device Owner ativo)
Confirma pela API que `isUninstallBlocked` responde `true` e testa a gravação da senha em arquivo
separado. Não use `connectedDebugAndroidTest`: ele desinstala o app no final.
```bash
./gradlew assembleDebug assembleDebugAndroidTest
./harness/instrumented.sh   # instala, ativa o Device Owner e roda; o CI usa o mesmo script
```

## Outros usuários e modo seguro
A suspensão só vale no usuário principal: no convidado, os apps bloqueados abriam (visto no emulador, API 37). Por
isso `LimitEnforcer` mantém `DISALLOW_ADD_USER`, `DISALLOW_USER_SWITCH` e `DISALLOW_SAFE_BOOT` (`setEscapesBlocked`),
mesmo sem limites. "Remover controle" desfaz as três.
- `DISALLOW_USER_SWITCH` vale para todos os usuários. Antes de ativá-la, o Keyout volta ao principal (`switchUser`),
  para ninguém ficar preso em outro.
- Usuários que já existem não são apagados, mas ficam inacessíveis até o controle ser removido.
- Restaurar o aparelho de fábrica continua possível: sem a senha e sem o código, é a única saída no release.

## Senha do responsável
- Sem a senha e sem o código de recuperação, não há saída pelo app. No debug resta o plano B; no
  release, nenhuma. O mesmo vale se o arquivo da senha for danificado: o app se recusa a criar outra.
- Com o armazenamento cheio, nem a senha certa entra: toda tentativa precisa ser gravada antes.
- Em Configurações, "Alterar senha" pede a senha atual e mantém o código de recuperação.
- A espera por tentativas erradas usa o tempo desde a inicialização, não a data e hora. Se o aparelho
  reiniciar durante a espera, ela recomeça.
- O PBKDF2 (600 mil iterações) é calculado com `Mac`, em código nativo, e não com `SecretKeyFactory`, que no
  Android é Java. O hash é idêntico. No emulador (API 37), conferir a senha caiu de 2,4 s para 1,4 s.
- As telas só têm animação de entrada: uma transição de saída deixaria a área do responsável visível ao bloquear.
- `FLAG_SECURE` deixa as capturas de tela pretas. Para automatizar, use `uiautomator dump`.

## Versão de release
- A assinatura usa `keystore.properties`, na raiz e fora do Git. Sem esse arquivo, o APK sai sem assinatura, como no CI.
- Só a release passa pelo R8. Antes de publicar, instale o APK de release em emulador e confira senha, bloqueio e
  "Remover controle": um erro do R8 já fez o app fechar ao abrir sem que lint, testes ou build acusassem.
- O guia de remoção para usuários está em `docs/remover.md` e `docs/removing.md`.
