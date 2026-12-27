# Removing Keyout

**English** · [Português](remover.md)

You need the parent password. If you forgot it, tap **Forgot password** and use the recovery code.

## Basic protection

1. Open Keyout and enter the password.
2. In **Settings**, tap **Turn off protection**, at the bottom of the screen, and confirm.
3. Uninstall Keyout like any other app.

Basic protection doesn't prevent uninstalling, so step 3 also works on its own.

## Full protection (Device Owner)

Android refuses to uninstall a device owner, so **remove control first**:

1. Open Keyout and enter the password.
2. In **Settings**, tap **Remove control**, at the bottom of the screen.
3. Enter the password and confirm. Suspended apps are restored and Keyout is no longer the device owner.
4. Uninstall Keyout.

If Keyout says that some apps are still suspended, control was not removed. Try again before uninstalling.

> [!CAUTION]
> With full protection, losing both the password and the recovery code leaves no way out through the app. In the release
> version, `adb` can't remove control either: what remains is a factory reset, which erases everything on the device.

## What is deleted

Uninstalling deletes the password, the limits and the usage history. They are excluded from Android backups and device
transfers, so they don't come back when you reinstall.
