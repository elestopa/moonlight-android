# Suspender el PC desde Lunimbo

[English below](#suspend-the-pc-from-lunimbo)

*Cerrar el juego y suspender el PC*, en el menú de la partida, usa un comando que añades tú en Apollo. Lunimbo no puede suspender el PC por su cuenta.

> Por ahora solo está en las versiones de Pruebas, desde la 540. La Estable todavía no lo lleva.

1. En el PC, abre la web de Apollo y entra en su configuración.
2. En los comandos del servidor (*Server Commands*), añade uno con el nombre `Suspender`. No hace falta que sea con permisos de administrador.
3. Pon esta orden:

   ```
   powershell -NoProfile -WindowStyle Hidden -Command "Start-Sleep 10; Add-Type -AssemblyName System.Windows.Forms; [System.Windows.Forms.Application]::SetSuspendState('Suspend', $false, $false)"
   ```

4. Guarda y reinicia Apollo. Lunimbo lee los comandos al conectar.

**Por qué espera 10 segundos:** Lunimbo manda la orden y después cierra el juego. Si el PC se suspende al momento, puede quedarse el juego abierto. Pasa con comandos sin espera, como el `Sleep` del [wiki de Apollo](https://github.com/ClassicOldSong/Apollo/wiki/Server-Commands).

**Qué nombres reconoce:** los que empiezan por *Suspend…*, *Suspens…*, *Sleep*, *Dormir* o *Hibern…*. Antes de hacer nada te enseña cuál va a usar.

**Si no aparece:** en Apollo, el aparato necesita el permiso *Server Command*. Sunshine no tiene estos comandos.

**Sin probar:** esta orden no se ha probado todavía en ningún PC con Apollo.

**Encenderlo después:** en Lunimbo, elige el PC apagado y *Encender y entrar*. Necesita Wake-on-LAN activado en el PC.

---

# Suspend the PC from Lunimbo

*Close the game and suspend the PC*, in the menu during a stream, uses a command that you add in Apollo. Lunimbo can't suspend the PC on its own.

> For now it is only in the Testing versions, from 540 on. Stable doesn't have it yet.

1. On the PC, open Apollo's web page and go to its configuration.
2. In *Server Commands*, add one called `Suspend`. It doesn't need administrator rights.
3. Use the command above.
4. Save and restart Apollo. Lunimbo reads the commands when it connects.

**Why it waits 10 seconds:** Lunimbo sends the command and then closes the game. If the PC suspends at once, the game may stay open.

**Names it recognises:** those starting with *Suspend…*, *Sleep*, *Dormir* or *Hibern…*. It shows which one it will use before doing anything.

**If it doesn't show up:** the device needs the *Server Command* permission in Apollo. Sunshine doesn't have these commands.

**Not tested:** this command hasn't been tried on any PC with Apollo yet.
