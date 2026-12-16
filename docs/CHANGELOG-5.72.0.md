# SIEGE 5.72.0 — Interfaz táctica y evidencia a escala nativa

**Estado:** en preparación; no publicado · **Tipo:** mod cliente para Forge 1.20.1.

Esta tanda revisa la superficie visual y la presentación de evidencia multimedia sin
alterar el servidor, los mundos ni el protocolo.

## 1. Lenguaje visual táctico

- Los paneles y controles adoptan superficies azul petróleo, bordes gris acero y
  acentos contenidos. Se conservan las diferencias entre estados, pantallas y
  funciones; no se reemplaza la interfaz por una plantilla única.
- El encabezado compartido utiliza el panel común de SIEGE y deja de superponer
  una segunda transición de entrada sobre la transición existente.
- Diagnóstico conserva accesos directos a Estado del cliente y Ajustes.

## 2. Sin paleta global ni Ctrl+K

Se retiró el atajo global y se eliminaron la pantalla, el diseño y las pruebas
propias de la paleta. El README activo ya no presenta esa función. Las referencias
de changelogs anteriores se conservan como historial de las versiones publicadas.

## 3. Third Justice sin resolución inventada

- El MP4 directo incompleto no se trata como fuente válida. La preparación usa el
  transporte base64 validado, conserva las dimensiones originales y solo reduce
  entradas que superen 1024 píxeles por eje.
- El recurso suministrado mide 256×144; la extracción de prueba produce 10 fps y
  mantiene la duración completa. Los tres fotogramas de vista previa y los
  metadatos de la Biblioteca siguen las dimensiones de salida.
- El visor de evidencia y la vista inline no amplían fotogramas de baja
  resolución. El indicador del reel completo también expone sus dimensiones.
- Los fotogramas generados durante el build permanecen fuera de Git.

## 4. Validación y publicación

El build mantiene Forge 1.20.1 y Java 17. La workflow manual de validación deja
`publish_release` desactivado por defecto; esta tanda no crea release ni despliega
una versión.
