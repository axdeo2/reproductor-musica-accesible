# Accesibilidad y diseño

La usuaria **no depende del texto**: se guía por **miniaturas, íconos, colores y posición**.
Por eso el diseño prioriza que todo sea **grande, reconocible, constante y a prueba de errores**,
conservando la apariencia de YouTube que ella ya conoce (familiaridad = menos aprendizaje).

## 1. Reglas de oro

1. **Familiar:** el mismo recorrido que YouTube móvil — barra superior con logo, feed de
   tarjetas con miniatura 16:9 a todo el ancho (avatar, título, artista debajo); tocar una
   tarjeta abre la **página del video** (video grande arriba, más música debajo); arrastrar el
   video hacia abajo lo achica a un **mini reproductor** flotante abajo a la derecha, y tocarlo
   lo agranda otra vez. Pantalla completa al girar. Lo que ya sabe hacer debe funcionar igual.
2. **Pocos elementos:** solo los botones que ella usa (anterior, reproducir/pausa, siguiente,
   repetir, pantalla completa, buscar, volver). Nada de menús de tres puntos, compartir, likes,
   comentarios ni guardar: serían controles que no hacen nada.
3. **Grande:** todo lo tocable mide **mínimo 64 dp**; el botón principal ▶/⏸ mide **96 dp**.
   (La guía general de Android es 48 dp; aquí se duplica por la motricidad.)
4. **Separado:** al menos **16 dp** entre botones para que un toque impreciso no active el vecino.
5. **Constante:** cada botón siempre está en el mismo lugar y tiene el mismo color.
6. **Sin castigo:** ningún toque puede "romper" nada. No hay acciones destructivas al alcance de
   la niña; las opciones peligrosas están en la zona del cuidador.
7. **Respuesta inmediata:** cada toque da **vibración corta + animación visible** para que sepa
   que la app la "escuchó".

## 2. Colores (modo claro por defecto, modo oscuro opcional)

El cuidador puede activar el modo oscuro en su zona. El área del video siempre es negra.

| Token | Claro (defecto) | Oscuro | Uso |
|---|---|---|---|
| `fondo` | `#FFFFFF` | `#0F0F0F` | Fondo general (barra superior, zona del cuidador) |
| `feed` | `#F2F2F2` | `#0F0F0F` | Fondo de la lista de Inicio, igual que YouTube |
| `tarjeta` | `#FFFFFF` | `#212121` | Tarjeta de cada video en el feed (esquinas redondeadas) |
| `superficie` | `#F2F2F2` | `#272727` | Botones secundarios, círculos de íconos |
| `texto` | `#0F0F0F` | `#FFFFFF` | Texto e íconos sobre el fondo |
| `gris` | `#606060` | `#AAAAAA` | Duración, "@artista", información secundaria |
| `foco` | `#E69500` | `#FFD600` | Ícono de ecualizador de las copias de la canción que suena |
| `verde` | `#117A30` | `#4CC76A` | Insignia "En el celular" |
| `rojo` | `#FF0033` | `#FF0033` | Botón principal ▶/⏸, progreso, ícono de "Sonando", ícono de la app |

- La **canción que suena** se ve en el video grande o en el mini reproductor. En el feed, sus
  tarjetas llevan el **ícono de ecualizador** (color `foco`) sobre la miniatura y la insignia
  "Sonando". Así sabe dónde está su canción sin marcos de color.
- El **rojo** se reserva para la acción principal, la barra de progreso y el ícono de "Sonando";
  no se usa para nada más (no confundir).
- `verde` sobre `tarjeta`: 5,4:1 (claro) y 7,4:1 (oscuro). El texto "Sonando" va en color `texto`
  con el ícono rojo, porque el rojo sobre blanco (4,0:1) no llega a AA en texto pequeño.
- Contrastes verificados para cumplir WCAG AA como mínimo, AAA donde sea posible.

## 3. Íconos

- Íconos **rellenos** (Material Symbols *Filled*), no de contorno: se reconocen mejor.
- Íconos **blancos dentro de un círculo** de `superficie` (secundarios) o `rojo` (principal),
  para que el área tocable sea visible, no solo el dibujo.
- Tamaño del dibujo ≥ 40 dp dentro de botones de 64–96 dp.
- Conjunto mínimo: ⏮ anterior · ▶/⏸ · ⏭ siguiente · repetir · ⛶ pantalla completa · lupa (buscar) ·
  ⌄ achicar el video · ✕ cerrar el mini reproductor · flecha atrás (cerrar el buscador) ·
  ecualizador (tarjetas de la canción que suena).
- Cada botón tiene `contentDescription` (por si en algún momento se usa TalkBack o lo usa otra
  persona), aunque la usuaria no lo necesite.

## 4. Miniaturas

- En Inicio, cada video es una **tarjeta a todo el ancho** con la miniatura en **16:9**. No hay
  encabezados de sección: solo el feed.
- Debajo de la miniatura, en la tarjeta: **avatar circular** con la inicial del artista (color
  estable por artista, siempre el mismo), **título en 2 líneas**, **"@artista"** y una **insignia de
  origen**: "En el celular" (verde), "Para ti" o "En YouTube" (resultados de búsqueda). La canción
  que suena lleva la insignia **"Sonando"** (ícono rojo).
- El **título es opcional** (se puede ocultar desde la zona del cuidador); la miniatura es lo
  que ella reconoce.
- Duración en la esquina inferior derecha de la miniatura (como YouTube), solo como referencia visual.
- Al tocar una tarjeta (+ vibración) se abre la **página del video**, como en YouTube: el video
  grande arriba a todo el ancho y, debajo, el título, el avatar con "@artista" y **más música**
  (el mismo feed) para seguir bajando y elegir otra. Tocar la tarjeta de la canción que ya suena
  solo abre la página, no la reinicia.
- **Controles sobre el video grande:** el primer toque solo los muestra. Aparecen ⌄ achicar
  (arriba a la izquierda), anterior, ▶/⏸ rojo de **96 dp**, siguiente, repetir (abajo a la
  izquierda) y pantalla completa (abajo a la derecha). Se ocultan solos a los **4 s** si el video
  suena; en pausa quedan visibles.
- **Barra de progreso** roja y fina abajo del video (grande y mini).
- **Achicar:** arrastrar el video grande **hacia abajo** lo convierte en el mini reproductor
  (un movimiento rápido basta; si no, gana la mitad más cercana). También lo achican ⌄ y Atrás.
- **Mini reproductor** flotante abajo a la derecha (60 % del ancho), con el video, ▶/⏸ rojo de
  **64 dp** y ✕ cerrar de **64 dp**. Tocar el resto del video, o arrastrarlo hacia arriba, abre de
  nuevo la página del video. ✕ pausa la música y oculta el mini reproductor hasta que elija otra
  canción.

## 5. Protección contra toques accidentales

| Mecanismo | Detalle |
|---|---|
| Acción al **soltar**, no al tocar | Si arrastra el dedo fuera del botón, no se activa |
| Tolerancia de movimiento | Un toque con pequeño temblor (≤ 24 dp de desplazamiento) sigue contando como toque, no como desplazamiento |
| **Anti-rebote** | Tras un toque, el mismo botón ignora toques durante 600 ms (evita pausar/reanudar repetido) |
| **Ignorar multitoque** | Si hay 2+ dedos o la palma en pantalla, no se procesa ningún toque |
| Gestos complejos desactivados | Sin pellizcar ni deslizar para cerrar. Única excepción: **arrastrar el video hacia abajo/arriba** para achicarlo o agrandarlo, porque ella ya lo hace en YouTube; siempre tiene un botón equivalente (⌄ o tocar el mini reproductor). El **doble toque para ±10 s** queda configurable (por defecto **apagado**) |
| Controles del video | Primer toque sobre el video grande (o en pantalla completa) solo **muestra** los controles; recién el segundo toque actúa |
| Desplazamiento de listas | Desplazamiento normal (ella ya lo domina en YouTube), con "rebote" visible al final |

## 6. Sonido y volumen

- **Volumen máximo configurable** por el cuidador (protección auditiva). `VolumeLimiter` corrige
  el volumen si se sube por encima del límite con los botones físicos.
- La música **no se detiene** al ir a Inicio; solo se pausa con el botón ⏸.
- Al reabrir la app, continúa donde se quedó (último video y posición).

## 7. Zona del cuidador (oculta)

- Acceso: **mantener presionado 5 segundos** el logo de la barra superior de Inicio ("Música") →
  aparece un teclado numérico → **PIN de 4 dígitos**.
- Un toque corto o un toque largo menor a 5 s **no hace nada visible**, para que la niña no la
  descubra.
- Si el PIN se olvida: se puede restablecer reinstalando la app (borrando datos).

## 8. Ícono de la app

La familia quiere un ícono **rojo tipo "botón de play"**, que la niña asocie con su música:
rectángulo redondeado rojo con triángulo blanco al centro.

> **Nota (proyecto open-source):** el logo y el nombre "YouTube" son marcas registradas de
> Google. Por eso el ícono es un **dibujo propio** (vector adaptativo en
> `app/src/main/res/drawable/ic_launcher_foreground.xml`) con el concepto genérico de "botón de
> play" — rojo, redondeado, triángulo blanco — sin copiar el archivo oficial ni usar el nombre
> "YouTube" en la app, el código o el repositorio. Si alguna vez se publica en una tienda
> (Google Play, F-Droid), conviene cambiar el ícono por uno menos parecido para evitar reclamos
> por confusión de marca.

Nombre visible de la app sugerido: **"Música"** (o el nombre de la niña, p. ej. "Música de ___").

## 9. Validación con la usuaria

Checklist para cada sesión de prueba (fase 7):

- [ ] ¿Reconoce el ícono y abre la app sola?
- [ ] ¿Encuentra y elige el video que quiere?
- [ ] ¿Cambia de canción desde el feed (tocando otra tarjeta o con siguiente en el video)?
- [ ] ¿Encuentra un video con la lupa y vuelve a la lista con la flecha atrás?
- [ ] ¿Gira el celular y vuelve sin perderse?
- [ ] ¿Hubo toques accidentales? ¿Dónde? (ajustar tamaños/espaciado)
- [ ] ¿En algún momento pidió ayuda? ¿Por qué?
