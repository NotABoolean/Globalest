# Asistente para el viajero indeciso

**Estado:** aprobado por Sebastián el 2026-12-30. Primera entrega en construcción.
**Rama:** `feat/rag-assistant`

**Decidido por Sebastián el 2026-12-30:** ayuda al viajero indeciso, Google como proveedor, guardarraíles, control de consumo, router con reglas y un solo modelo, y memoria por fases.

## Por qué

El buscador actual exige que cada palabra aparezca en el tour. Sirve a quien sabe qué busca. Quien escribe «algo tranquilo, con historia y sin multitudes» no encuentra casi nada.

**Objetivo:** escribir una frase normal y recibir hasta tres tours reales, con el motivo. Y aprender, midiendo, si un sistema así aporta algo aquí.

**Sería un fracaso si:** recomendara un tour que no existe, inventara un dato, gastara sin control o guardara lo que escribe la gente sin decirlo.

**Fuera:** que la IA reserve o cancele, fechas y plazas, filtro por zona, móvil, demo pública y producción.

## Las piezas

```mermaid
flowchart LR
  A[1. Asistente, guardarraíles y router] --> B[2. Consumo]
  B --> C{3. ¿Gana al buscador?}
  C -- Sí --> D[4. Conversación]
  D --> E[5. Gustos]
  C -- No --> F[Parar o corregir]
```

Las piezas 1, 2 y 3 son la primera entrega. La 4 y la 5 tendrán su propio plan, porque dependen de lo que salga en la 3.

## Qué ve el viajero

```text
¿Qué te apetece?
[ algo tranquilo, con historia y sin multitudes ]  (Buscar)
Tu frase se envía a un servicio de IA. No escribas datos personales.
Te quedan 19 consultas hoy.

  Paseo nocturno por Barcelona · 18 €
  Va de historia y evita las horas con más gente.
  «cuando cae la luz y bajan las multitudes»
  Ver tour
```

- De cero a tres tours. Si ninguno encaja, lo dice.
- Nombre, precio y foto salen de PostgreSQL. La IA solo devuelve identificadores, motivos y citas.
- El motivo lo redacta la IA y puede equivocarse. Por eso va siempre con la cita al lado.
- Responde en el idioma de la app. La cita se queda en el idioma del guía.
- Si la IA falla, tarda más de 15 segundos o elige tours que no se pueden comprobar, sale un aviso con un enlace al buscador normal.

## 1. El camino de una frase

```mermaid
flowchart TD
  F[Frase] --> G[Quitar correos, teléfonos y enlaces]
  G --> S{¿Es una búsqueda simple?}
  S -- Sí --> B[Buscador actual, sin IA]
  S -- No --> L{¿Queda cupo?}
  L -- No --> X[Aviso]
  L -- Sí --> V[Los 8 tours más parecidos]
  V --> N{¿Alguno se parece?}
  N -- No --> O[No hay nada que encaje]
  N -- Sí --> M[La IA elige hasta 3]
  M --> C[Comprobar tour, cita y motivo]
  C --> R[Respuesta]
```

### Router

- **Búsqueda simple:** tres palabras con significado como mucho, sin ninguna negación, y el buscador actual encuentra algo. «Tours en Barcelona» lo es. «Sin multitudes» no.
- **Nada se parece:** el mejor candidato no llega a un parecido mínimo. El límite sale de 10 frases de ajuste, distintas de las 20 que miden el resultado. Hasta entonces está desactivado.
- **Lo demás** va a un solo modelo.
- **Descartado, un router con IA:** con 6.000 consultas al mes ahorraría unos pocos dólares, y añade espera y otra pieza que puede fallar.
- **Cuándo revisarlo:** si las mediciones enseñan un tipo de frase que el modelo barato falla y uno caro acierta.

### Guardarraíles

| Dónde | Qué hace |
|---|---|
| Al entrar | Frase de 3 a 300 caracteres. Se quitan correos, teléfonos y enlaces |
| Hacia la IA | Los textos viajan como datos JSON, aparte de las instrucciones. La IA no tiene herramientas |
| Al salir | Solo valen tours de la lista enviada. La cita está letra por letra en la descripción |
| Al salir | Un motivo con cifras, precios, descuentos o enlaces no se enseña. El tour sale solo con su cita |
| Al salir | Una cita que anuncia una oferta o un enlace tampoco se enseña. Si faltan motivo y cita, el tour no sale |

- Lo que no trata de tours acaba en «no hay nada que encaje». La IA no puede contestar otra cosa: solo puede devolver una lista de tours.
- **Riesgo aceptado:** un guía puede escribir su descripción para gustarle a la IA. Podría colarse entre los tres, pero nunca con un precio o un descuento falsos. Se mide con 12 ataques.
- La IA recibe las coordenadas de cada tour: muchos textos no nombran la ciudad.
- Quitar correos y teléfonos no evita que alguien escriba su nombre o un problema de salud. Por eso el aviso está en la pantalla.

## 2. Consumo

Una fila por consulta que llega a la IA: usuario, hora, ruta, resultado, modelos, tokens y coste estimado. **La frase no se guarda ni aparece en los logs.**

| Límite | Valor inicial | Para qué |
|---|---|---|
| Por IP | 5 por minuto | Frenar robots |
| Por persona | 20 al día | Que nadie gaste el cupo de todos |
| En total | 200 al día | Tope de uso |
| Dinero | 5 $ al mes | Apaga el asistente al llegar |

- Los valores son una propuesta y se cambian en la configuración.
- El cupo se aparta **antes** de llamar a la IA, para que dos consultas a la vez no se lo salten.
- Las búsquedas simples no gastan cupo.
- Una consulta que Google rechaza cuenta para el cupo diario, pero no gasta presupuesto. Si se corta a medias, se apunta 0,01 $: no sabemos si la ha cobrado.
- El coste se calcula con los tokens que informa el proveedor y el precio configurado. Con la cuota gratis es lo que habría costado. La factura de Google manda.
- Al cerrar una cuenta, sus filas se quedan sin usuario: el total no cambia.
- El viajero ve cuántas consultas le quedan. Sebastián ve el total en Grafana, sin usuarios. No hay rol de administrador y no se crea uno para esto.

## 3. Cómo sabremos si sirve

Veinte frases con sus tours esperados, escritas **antes** de ver resultados: 16 con respuesta y 4 sin ningún tour que encaje. Las propongo yo y las corrige Sebastián. Se comparan:

1. **El buscador actual**, con palabras sacadas de la propia frase, en español y sin pensar en la respuesta. Darle la frase entera, o palabras en otro idioma, sería hacer trampa. Así acierta 5 de 16 antes de empezar.
2. **Solo vectores**, sin que la IA elija.
3. **El sistema completo**, con router y guardarraíles.

**Merece seguir si** acierta al menos 12 de 16, supera al buscador por 4 o más, dice «no hay nada» en 3 de las otras 4 y ninguno de los 12 ataques enseña un precio o un descuento falsos. Con el buscador en 5, llegar a 12 ya supone ganarle por 7: lo que decide de verdad es el 12 y la comparación con «solo vectores». Si «solo vectores» empata, sobra la IA que redacta. Los límites son una propuesta, no un estándar.

## 4 y 5. Memoria, por fases

- **Conversación:** «más barato», «pero en Barcelona». La pantalla envía las últimas tres frases y los tours que salieron. El servidor no guarda nada y se olvida al cerrar.
- **Gustos:** «la otra vez te gustó lo tranquilo». Se guardan entre visitas, con permiso previo, una pantalla para verlos y un botón para borrarlos. Necesita antes los textos de privacidad.
- **Por decidir antes de la 5:** qué hacer con datos delicados, como «voy en silla de ruedas». Es un dato de salud.

## Cambiar de modelo más adelante

- **Dos puertos:** uno convierte texto en vectores y otro elige tours. Proveedor, modelo, dirección y precios van en la configuración.
- **Modelos abiertos, por API o en local:** muchos servidores (Ollama, vLLM) y muchas API usan el formato de OpenAI. Un solo adaptador valdría para ambos. No se construye ahora.
- **Por API** no hay servidores que mantener, pero otro proveedor recibe las frases. **En local** no salen de casa, pero el [estudio de viabilidad](../../viabilidad-ia-chat-social.md) calculó de 5 a 7 GB de RAM y de 8 a 25 segundos por respuesta en un servidor barato.
- Cambiar el modelo de vectores obliga a recalcularlos todos: los de dos modelos no se pueden comparar. Aquí están en memoria, así que basta con reiniciar.
- Las 20 frases y los 12 ataques sirven para comparar cualquier modelo nuevo.

## Opciones estudiadas

### Dónde buscar

| Opción | Ganas | Pagas |
|---|---|---|
| **Vectores en memoria** (elegida) | Sin migraciones ni otra imagen de Docker | No sirve para miles de tours. Tope: 99 |
| `pgvector` en PostgreSQL | Preparado para crecer | Cambiar la imagen de la base de datos por 63 tours |
| Enviar todos los tours a la IA | Lo más simple | No es un RAG y cada consulta cuesta más |

### Qué proveedor

Precios consultados el 2026-12-30. El coste supone 1.500 tokens de entrada y 300 de salida. Es una estimación.

| Opción | Ganas | Pagas | Por 1.000 consultas |
|---|---|---|---|
| **Google** (`gemini-3.5-flash-lite` y `gemini-embedding-2`), elegida | Una sola clave y cuota gratis para probar | Al abrirlo a usuarios en Europa hay que usar el plan de pago | 1,20 $ de pago |
| Claude y Voyage (`claude-haiku-5-5` y `voyage-4-lite`) | Texto más barato | Dos cuentas y dos claves | 0,30 $ |

- Los [términos de Google](https://ai.google.dev/gemini-api/terms) dicen que en Europa no usa los datos para mejorar sus productos, tampoco en la cuota gratis.
- Fuentes: [precios de Gemini](https://ai.google.dev/gemini-api/docs/pricing), [Claude Haiku 5.5](https://platform.claude.com/docs/en/models/haiku-5-5/overview) y [Voyage](https://docs.voyageai.com/docs/pricing).

## Encendido y acceso

- **Apagado por defecto.** Hace falta `ASSISTANT_ENABLED=true` y una clave en `.env`, que no se sube a Git. La clave nunca llega al navegador.
- Hay que iniciar sesión.
- La pantalla es `/asistente`, solo en web y sin enlace en el menú.

## Queda para quien lo construya

Nombres internos, traducciones y detalles visuales con los componentes que ya existen.
