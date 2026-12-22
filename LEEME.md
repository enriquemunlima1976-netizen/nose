# Leyendas (Minecraft 1.20.1 Forge)

## Compilar en GitHub (sin instalar herramientas)
1. Crea un repositorio en github.com y sube todo el contenido de esta carpeta,
   incluida la carpeta oculta `.github`.
2. Abre la pestaña **Actions** y espera a que termine "Compilar mod".
3. Descarga **mod-leyendas** (abajo, en Artifacts) y descomprímelo.

## Compilar en tu PC
Necesitas Java 17 y Gradle 8.8. En esta carpeta ejecuta `gradle build`.
El mod queda en `build/libs/`.

## Instalar
Instala Forge 1.20.1 (47.3.0 o superior) y copia el `.jar` en la carpeta `mods`.

## Jugar
- Los emblemas están en la pestaña Combate del modo creativo.
- En supervivencia: 4 lingotes de oro en las esquinas, 1 diamante al centro y
  4 del material del héroe en los lados (azúcar, polvo de blaze, hilo o redstone).
- Clic derecho: transformarte. Agachado + clic derecho: volver a la normalidad.
- Teclas R, G y V (se cambian en Controles).
- Centella corre sobre el agua mientras esprinta. Tejesombras trepa al chocar con una pared.

## Villanos (jefes)
| Villano | Vida | Ataques | Invocar en supervivencia (huevo + diamante + ...) |
|---|---|---|---|
| Baronesa Escarcha | 180 | Lanza de hielo, ventisca | hielo azul |
| Titán de Roca | 300 | Embestida, terremoto (salta para esquivarlo) | obsidiana |
| Doctora Toxina | 160 | Nube venenosa, curación y mareo | ojo de araña fermentado |
| Rey Eclipse | 450 | Golpe desde las sombras, siervos | estrella del Nether |

Antes de atacar sueltan partículas durante 1 segundo. Con menos de la mitad de
la vida atacan más seguido y corren más. No aparecen en dificultad Pacífica.
En creativo, sus huevos están en la pestaña de huevos generadores.
