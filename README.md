# Asistente de Voz para Android

Aplicación Android nativa para ejecutar comandos de voz y acciones de accesibilidad.

## Funciones previstas
- Abrir WhatsApp, Instagram y Facebook cuando estén instalados.
- Reconocer comandos en español: subir, bajar, volver atrás, inicio y presionar uno/dos/tres.
- Configurar tres puntos táctiles y mover sus controles flotantes.
- Ajustar brillo cuando el usuario conceda el permiso correspondiente.
- Modo de escucha activado explícitamente por el usuario, con indicador visible y notificación persistente.

## Seguridad y privacidad
- El micrófono solo se usa después de que el usuario active la escucha.
- El servicio de accesibilidad se habilita manualmente en Ajustes de Android.
- Los controles flotantes requieren permiso de superposición.
- No se envía audio a servidores propios. El reconocimiento puede depender del proveedor de voz instalado y de su disponibilidad sin conexión.
- Android puede limitar el uso del micrófono en segundo plano; la aplicación informará cuando la escucha no esté disponible.

## Desarrollo
Proyecto Android nativo con Kotlin. Paquete inicial: `com.cubadrak.voicecontrol`.
