/**
 * Crea en tu cuenta de Google el formulario para probar Globalest con gente cercana.
 *
 * 1. Pon la dirección de la demo en DEMO_URL.
 * 2. Pega este archivo en https://script.google.com (Nuevo proyecto) y pulsa «Ejecutar».
 * 3. Los enlaces para editar y para compartir salen en el registro de ejecución.
 *
 * Cada ejecución crea un formulario nuevo: no cambia los anteriores.
 */
const DEMO_URL = '';

function crearFormulario() {
  if (!/^https:\/\/\S+$/.test(DEMO_URL)) {
    throw new Error('Antes de ejecutar, pon en DEMO_URL la dirección de la demo (https://…).');
  }

  const form = FormApp.create('Prueba Globalest y dime qué te parece');
  form
    .setDescription(
      'Globalest es una web para descubrir y reservar tours locales sobre un mapa. ' +
        'Está en pruebas y necesito tu opinión sincera: lo que no te guste es lo que más me ayuda.\n\n' +
        'Son unos 10 minutos: primero pruebas la web y después respondes. ' +
        'No se pide tu nombre ni tu correo.'
    )
    .setCollectEmail(false)
    .setProgressBar(true)
    .setConfirmationMessage('¡Gracias! Tu opinión me ayuda a decidir qué mejorar primero.');

  const escala = (titulo, bajo, alto) =>
    form.addScaleItem().setTitle(titulo).setBounds(1, 5).setLabels(bajo, alto).setRequired(true);
  const opciones = (titulo, valores) =>
    form.addMultipleChoiceItem().setTitle(titulo).setChoiceValues(valores).setRequired(true);
  const texto = (titulo) => form.addParagraphTextItem().setTitle(titulo);

  // --- Sobre ti ---
  opciones('¿Qué edad tienes?', ['18-24', '25-34', '35-44', '45-54', '55 o más']);
  opciones('¿Cuántas veces has reservado un tour o una actividad por internet en los últimos 12 meses?', [
    'Ninguna',
    '1 o 2',
    '3 o más',
  ]);

  // --- La prueba ---
  form
    .addPageBreakItem()
    .setTitle('Ahora, prueba la web')
    .setHelpText(
      `Abre ${DEMO_URL} en otra pestaña y vuelve aquí al terminar.\n\n` +
        'Intenta hacer esto sin pedir ayuda:\n' +
        '1. Busca un tour que te apetezca en Barcelona.\n' +
        '2. Abre su ficha y mira las fotos, la ruta y las opiniones.\n' +
        '3. Resérvalo para dos personas.\n' +
        '4. Encuentra tu reserva y cancélala.\n\n' +
        'Es una demo: los tours son inventados y no se cobra nada. ' +
        'Si te pide datos para entrar, no uses una contraseña tuya de verdad.'
    );
  opciones('¿Con qué la has probado?', ['Móvil', 'Ordenador', 'Tableta']);
  form
    .addGridItem()
    .setTitle('¿Has podido hacer cada paso?')
    .setRows(['Encontrar un tour', 'Entender la ficha del tour', 'Reservar', 'Cancelar la reserva'])
    .setColumns(['Sí, fácil', 'Sí, pero me costó', 'No pude', 'No lo intenté'])
    .setRequired(true);
  texto('¿En qué momento te has atascado o has dudado?').setHelpText('Si en ninguno, déjalo en blanco.');

  // --- Uso y diseño ---
  form.addPageBreakItem().setTitle('Uso y diseño');
  escala('¿Cómo de fácil te ha resultado usarla?', 'Muy difícil', 'Muy fácil');
  escala('¿Cómo de fluida ha sido la navegación?', 'Lenta o a tirones', 'Muy fluida');
  escala('¿Cómo de cómodo ha sido buscar tours en el globo y el mapa?', 'Muy incómodo', 'Muy cómodo');
  escala('¿Qué te parece el diseño?', 'No me gusta nada', 'Me gusta mucho');

  // --- Reservar ---
  form
    .addPageBreakItem()
    .setTitle('¿Reservarías aquí?')
    .setHelpText('Imagina que los tours son reales y se paga en la web.');
  escala('¿Cuánta confianza te da para pagar en ella?', 'Ninguna', 'Mucha');
  escala('Si viajaras el mes que viene, ¿reservarías un tour aquí?', 'Seguro que no', 'Seguro que sí');
  texto('¿Cuál es el motivo principal de esa respuesta?').setRequired(true);
  form
    .addCheckboxItem()
    .setTitle('¿Qué te haría falta para reservar con tranquilidad?')
    .setHelpText('Marca como mucho tres.')
    .setChoiceValues([
      'Más opiniones de otros viajeros',
      'Saber quién organiza el tour',
      'Más fotos o más información',
      'Un método de pago conocido',
      'Cancelación gratuita',
      'Atención al cliente',
      'Mejores precios',
      'Más tours para elegir',
      'Nada, ya reservaría',
    ])
    .showOtherOption(true)
    .setValidation(FormApp.createCheckboxValidation().requireSelectAtMost(3).build())
    .setRequired(true);

  // --- Para terminar ---
  form.addPageBreakItem().setTitle('Para terminar');
  texto('¿Qué es lo que más te ha gustado?');
  texto('Si pudieras cambiar una sola cosa, ¿cuál sería?').setRequired(true);

  form.setPublished(true);

  Logger.log('Para editarlo: ' + form.getEditUrl());
  Logger.log('Para compartirlo: ' + form.getPublishedUrl());
}
