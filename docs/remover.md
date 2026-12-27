# Como remover o Keyout

[English](removing.md) · **Português**

É preciso ter a senha do responsável. Se você a esqueceu, toque em **Esqueci a senha** e use o código de recuperação.

## Proteção básica

1. Abra o Keyout e informe a senha.
2. Em **Configurações**, toque em **Desativar proteção**, no fim da tela, e confirme.
3. Desinstale o Keyout como qualquer outro app.

A proteção básica não impede a desinstalação, então o passo 3 também funciona sozinho.

## Proteção completa (Device Owner)

O Android não deixa desinstalar o proprietário do dispositivo, por isso **remova o controle antes**:

1. Abra o Keyout e informe a senha.
2. Em **Configurações**, toque em **Remover controle**, no fim da tela.
3. Informe a senha e confirme. Os apps suspensos são reativados e o Keyout deixa de ser o proprietário do dispositivo.
4. Desinstale o Keyout.

Se o Keyout avisar que algum app continua suspenso, o controle não foi removido. Tente de novo antes de desinstalar.

> [!CAUTION]
> Na proteção completa, perder a senha e o código de recuperação deixa você sem saída pelo app. Na versão de release, o
> `adb` também não remove o controle: resta restaurar o aparelho de fábrica, o que apaga tudo.

## O que é apagado

A desinstalação apaga a senha, os limites e o histórico de uso. Eles ficam fora dos backups e das transferências do
Android, por isso não voltam se você reinstalar.
