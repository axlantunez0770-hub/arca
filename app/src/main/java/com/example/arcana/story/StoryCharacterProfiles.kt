package com.example.arcana.story

/**
 * Expedientes narrativos y de combate para TODAS las 28 entidades existentes de ARCANA.
 * Conserva sus identidades, nombres y dimensiones originales sin modificar reglas ni habilidades del juego.
 */
object StoryCharacterProfiles {

    val ALL: Map<String, CharacterCombatProfile> = listOf(
        // ==================== LOS TERRÍCOLAS ====================
        CharacterCombatProfile(
            characterId = "driade_silvestre",
            primaryPower = "Manipulación de raíces fósiles y savia pétrea.",
            secondaryAbility = "Sentido sísmico a través del subsuelo vivo.",
            signatureTechnique = "Cepo de Madera Vieja",
            ultimateTechnique = "Catedral de Raíces Sellarroca",
            weakness = "Fuego sostenido y sequía prolongada; se debilita fuera del suelo natural.",
            combatStyle = "Control territorial y contención paciente; atrapa antes de herir.",
            personalityInCombat = "Silenciosa y protectora; nunca golpea primero salvo que el valle sangre.",
            motivation = "Mantener sellada la grieta donde cayó la Carta Negra antes de que consuma el bosque.",
            relationships = listOf(
                "Rowan — confianza absoluta, aunque teme que él oculte algo sobre la última patrulla.",
                "Freya — desconfianza antigua por la escarcha que invade el norte.",
                "Bram — sospecha que el espantapájaros recuerda lo que ocurrió antes de la caída."
            ),
            firstAppearanceChapter = 1,
            currentLocation = "Valle de Basalto (Terrícolas)",
            narrativeStatus = "Activa · Mano derecha cicatrizada por tinta negra",
            secretiveNote = "Escuchó una voz desde el interior del altar que pronunció su verdadero nombre."
        ),
        CharacterCombatProfile(
            characterId = "explorador_verde",
            primaryPower = "Tiro de precisión con flechas rúnicas de fresno.",
            secondaryAbility = "Rastreo de huellas dimensionales y lectura de olores químicos.",
            signatureTechnique = "Doble Silbido (flecha señal + tiro oculto)",
            ultimateTechnique = "Disparo del Umbral Silencioso",
            weakness = "Baja resistencia en combate cuerpo a cuerpo prolongado.",
            combatStyle = "Hostigamiento a distancia, emboscadas y retirada calculada.",
            personalityInCombat = "Observador e impasible; evalúa salidas antes de tensar la cuerda.",
            motivation = "Encontrar a los aldeanos que desaparecieron sin dejar pisadas ni cadáveres.",
            relationships = listOf(
                "Sylva — juramento de custodia compartida.",
                "Nova — alianza incierta forjada durante una tormenta en las cumbres.",
                "Vex — rivalidad latente; nunca logra rastrear su sombra más de diez pasos."
            ),
            firstAppearanceChapter = 1,
            currentLocation = "Linde Norte del Valle (Terrícolas)",
            narrativeStatus = "Activo · Lleva la Carta Negra envuelta en cuero sellado",
            secretiveNote = "Recibió un mensaje grabado en una flecha que él mismo perdió hace seis años."
        ),
        CharacterCombatProfile(
            characterId = "herrero_forja",
            primaryPower = "Control térmico de mineral fundido y golpe cinético con martillo.",
            secondaryAbility = "Reconocimiento instantáneo de fracturas en armas, sellos y piedra.",
            signatureTechnique = "Yunque de Ceniza",
            ultimateTechnique = "Templado de la Séptima Veta",
            weakness = "Velocidad limitada y dependencia del desgaste físico acumulado.",
            combatStyle = "Presión frontal implacable y ruptura de armaduras.",
            personalityInCombat = "Seco, directo y terco; habla con el martillo cuando pierde la paciencia.",
            motivation = "Saldar la deuda de hierro que contrajo con el Osario antes de que cobren en vidas.",
            relationships = listOf(
                "Baston — obra máxima y compañero silencioso.",
                "Malakor — acreedor peligroso del Inframundo.",
                "Roderic — respeto mutuo entre dos hombres marcados por el fuego."
            ),
            firstAppearanceChapter = 1,
            currentLocation = "Fragua Subterránea (Terrícolas)",
            narrativeStatus = "Activo · El hierro de su taller vibra solo cada medianoche",
            secretiveNote = "Reconoció el metal del marco de la Carta Negra: él no lo forjó, pero lleva su marca."
        ),
        CharacterCombatProfile(
            characterId = "golem_runico",
            primaryPower = "Densidad mineral variable y ondas de choque por basalto.",
            secondaryAbility = "Resonancia con vetas turquesas que delatan fisuras dimensionales.",
            signatureTechnique = "Puño de Losa",
            ultimateTechnique = "Colapso Tectónico",
            weakness = "Las runas de sus juntas pueden sobrecargarse si recibe pulsos opuestos simultáneos.",
            combatStyle = "Escudo inamovible y contraataques demoledores en un solo golpe.",
            personalityInCombat = "Lento, literal y leal; obedece el deber sobre la supervivencia.",
            motivation = "Preservar la estabilidad del suelo bajo la Mesa Antigua.",
            relationships = listOf(
                "Thrain — su creador.",
                "Xylar — único que comprende las vibraciones de sus grietas."
            ),
            firstAppearanceChapter = 1,
            currentLocation = "Altar Central (Terrícolas)",
            narrativeStatus = "Agrietado levemente · Dos runas turquesas apagadas",
            secretiveNote = "Comenzó a grabar números en la piedra mientras nadie lo observa."
        ),

        // ==================== INFRAMUNDO ====================
        CharacterCombatProfile(
            characterId = "caballero_carmesi",
            primaryPower = "Esgrima pesada canalizada con fuego de ceniza oscura.",
            secondaryAbility = "Armadura juramentada que absorbe impactos si no retrocede.",
            signatureTechnique = "Tajo de Juramento",
            ultimateTechnique = "Pira del Nombre Perdido",
            weakness = "Si rompe una promesa o duda en combate, la llama de su yelmo se vuelve en su contra.",
            combatStyle = "Duelo clásico de honor y presión medida a corta distancia.",
            personalityInCombat = "Disciplinado y sombrío; prefiere resistir diez golpes que dar uno sucio.",
            motivation = "Impedir que la brecha abierta bajo el Osario alcance la superficie.",
            relationships = listOf(
                "Astrid — pasado compartido cuando aún llevaba su nombre Celestial.",
                "Malakor — tregua tensa e incómoda.",
                "Corvus — desconfía de sus muestras, pero necesita sus diagnósticos."
            ),
            firstAppearanceChapter = 2,
            currentLocation = "Puente de Cadenas (Inframundo)",
            narrativeStatus = "Herido en el hombro izquierdo por una herida que no sangra",
            secretiveNote = "La letra en la carta recibida desde la nada pertenece a un hermano caído."
        ),
        CharacterCombatProfile(
            characterId = "espantapajaros_hueco",
            primaryPower = "Inducción de parálisis por sugestión visual y rastro de brasa.",
            secondaryAbility = "Sustitución de su cuerpo por arpillera y humo seco.",
            signatureTechnique = "Cosecha del Miedo",
            ultimateTechnique = "Vigilia de los Cuervos de Ceniza",
            weakness = "Cuchillas consagradas o luz cenital directa deshacen sus costuras.",
            combatStyle = "Guerra psicológica, confusión y golpes en puntos ciegos.",
            personalityInCombat = "Inquietante y burlón; se detiene a mirar cuando alguien titubea.",
            motivation = "Custodiar la frontera seca… aunque ya no recuerda quién le dio la orden.",
            relationships = listOf(
                "Mirel — antigua conocida de antes de su transformación.",
                "Sylva — la vigila en silencio desde el borde quemado."
            ),
            firstAppearanceChapter = 2,
            currentLocation = "Sendero Calcinado (Inframundo)",
            narrativeStatus = "Activo · Sus costuras aparecen cosidas distinto cada amanecer",
            secretiveNote = "Murmura fechas que aún no han ocurrido."
        ),
        CharacterCombatProfile(
            characterId = "medico_peste",
            primaryPower = "Química de nieblas corrosivas y sedantes de ceniza verde.",
            secondaryAbility = "Detección de infecciones dimensionales mediante su linterna.",
            signatureTechnique = "Ampolla de Niebla Roja",
            ultimateTechnique = "Cuarentena Absoluta",
            weakness = "Dependencia de frascos finitos y vulnerabilidad a ataques supersónicos.",
            combatStyle = "Desgaste táctico, negación de espacio y lectura de síntomas.",
            personalityInCombat = "Clínico y desapegado; trata las heridas mientras toma notas.",
            motivation = "Comprender qué sustancia reescribe la tinta de la memoria en siete mundos.",
            relationships = listOf(
                "Vespera — intercambio científico en secreto.",
                "Roderic — paciente frecuente y reacio."
            ),
            firstAppearanceChapter = 2,
            currentLocation = "Laboratorio de Ceniza (Inframundo)",
            narrativeStatus = "Activo · Investiga la sangre negra hallada en una carta",
            secretiveNote = "Oculta tres muestras selladas que reaccionan solo cerca de los Espectrales."
        ),
        CharacterCombatProfile(
            characterId = "soberano_osario",
            primaryPower = "Dominio de gravedad ígnea y ataduras de juramento óseo.",
            secondaryAbility = "Presencia opresiva que consume la voluntad de combatientes fatigados.",
            signatureTechnique = "Decreto de Costillas",
            ultimateTechnique = "Tribunal del Trono Vacío",
            weakness = "Arrogancia estratégica: subestima las alianzas improbables entre dimensiones.",
            combatStyle = "Comandante absoluto; obliga al rival a luchar bajo sus condiciones.",
            personalityInCombat = "Frío, solemne y calculador; jamás levanta la voz.",
            motivation = "Conservar el control del Osario antes de que la anomalía disuelva sus contratos.",
            relationships = listOf(
                "Thrain — vieja deuda pendiente.",
                "Nyx-12 — le irrita que copie la geometría de sus sellos.",
                "Mirel — antigua carcelera a la que no se atreve a nombrar."
            ),
            firstAppearanceChapter = 2,
            currentLocation = "Salón del Osario (Inframundo)",
            narrativeStatus = "Activo · Preocupado por el robo de un pergamino en blanco",
            secretiveNote = "Uno de sus sellos más antiguos cambió de texto frente a sus ojos."
        ),

        // ==================== ESPECTRALES ====================
        CharacterCombatProfile(
            characterId = "sombra_nocturna",
            primaryPower = "Paso entre sombras e intangibilidad breve al borde de la luz.",
            secondaryAbility = "Borrado parcial de su presencia en memoria y sensores.",
            signatureTechnique = "Corte del Velo Roto",
            ultimateTechnique = "Noche sin Testigos",
            weakness = "Los destellos simultáneos desde ángulos opuestos lo obligan a solidificarse.",
            combatStyle = "Asalto relámpago, robo de objetos y desaparición inmediata.",
            personalityInCombat = "Irónico, impaciente y escurridizo; evita peleas que no pueda ganar en segundos.",
            motivation = "Descubrir para quién fue fabricada la llave que robó de la bóveda de Morgana.",
            relationships = listOf(
                "Morgana — objetivo pasado y posible aliada forzosa.",
                "K-09 — rival constante en los túneles de datos.",
                "Roderic — primer enfrentamiento serio terminado en empate inquietante."
            ),
            firstAppearanceChapter = 2,
            currentLocation = "Entre el Inframundo y el Plano Espectral",
            narrativeStatus = "Activo · Lleva una astilla oscura alojada en la capa",
            secretiveNote = "Recuerda un asesinato que asegura no haber cometido… pero la víctima sigue viva."
        ),
        CharacterCombatProfile(
            characterId = "espectro_roto",
            primaryPower = "Manipulación de cadenas espectrales que atan el movimiento y el eco.",
            secondaryAbility = "Percibe promesas rotas y remordimientos recientes.",
            signatureTechnique = "Eslabón de Condena",
            ultimateTechnique = "Prisión del Último Aliento",
            weakness = "Queda inmovilizada un instante cada vez que ancla una cadena mayor.",
            combatStyle = "Intercepción defensiva y anulación del impulso enemigo.",
            personalityInCombat = "Melancólica y resuelta; no busca destruir, sino impedir fugas peligrosas.",
            motivation = "Confirmar si la grieta actual está siendo forzada por lo mismo que juró encerrar.",
            relationships = listOf(
                "Bram — testigo de la noche en que sus grilletes se quebraron.",
                "Malakor — tensión silenciada por siglos."
            ),
            firstAppearanceChapter = 2,
            currentLocation = "Celdas de Bruma (Espectrales)",
            narrativeStatus = "Activa · Dos eslabones de su propia corona se han fundido",
            secretiveNote = "No fue ella quien rompió sus cadenas."
        ),
        CharacterCombatProfile(
            characterId = "kitsune_carmesi",
            primaryPower = "Fuegos fatuos que alteran la percepción espacial y engañan la vista.",
            secondaryAbility = "Lectura de recuerdos fragmentados tocando máscaras o pertenencias.",
            signatureTechnique = "Danza de Tres Luces",
            ultimateTechnique = "Ilusión del Camino Equivocado",
            weakness = "No puede sostener una mentira completa frente a observadores sin emociones.",
            combatStyle = "Engaño elegante, desviación y ataques precisos por la espalda.",
            personalityInCombat = "Astuta y sutil; esconde miedo real detrás de una sonrisa medida.",
            motivation = "Encontrar el origen de los recuerdos falsos que se filtran entre dimensiones.",
            relationships = listOf(
                "N’thak — única intérprete de sus tres miradas.",
                "Sable — compañero silencioso de patrulla."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Bosque de Niebla (Espectrales)",
            narrativeStatus = "Activa · Su máscara blanca presenta una grieta vertical",
            secretiveNote = "Una de sus llamas fatuas arde ahora en un color que ella no reconoce."
        ),
        CharacterCombatProfile(
            characterId = "farol_animas",
            primaryPower = "Atracción y resguardo de ecos psíquicos en su flama fría.",
            secondaryAbility = "Ilumina objetos desplazados de su época o dimensión real.",
            signatureTechnique = "Destello de Vigilia",
            ultimateTechnique = "Juicio del Farol Abierto",
            weakness = "Si su cristal se fisura, libera memorias caóticas que confunden a todos por igual.",
            combatStyle = "Apoyo táctico, revelación de trampas y protección espiritual.",
            personalityInCombat = "Impersonal y silencioso; solo se apaga ante un peligro abrumador.",
            motivation = "Mantener encendida la ruta de regreso para los desaparecidos.",
            relationships = listOf(
                "Morgana — tregua en el borde del crepúsculo.",
                "Hana — guía conjunta de ánimas perdidas."
            ),
            firstAppearanceChapter = 1,
            currentLocation = "Umbral del Crepúsculo (Espectrales)",
            narrativeStatus = "Activo · Su llama parpadeó por primera vez en siglos",
            secretiveNote = "Dentro del cristal apareció la silueta de una mano desconocida."
        ),

        // ==================== CELESTIALES ====================
        CharacterCombatProfile(
            characterId = "hechicero_astral",
            primaryPower = "Geometría astral y redirección de trayectorias mediante runas.",
            secondaryAbility = "Lectura de alineaciones celestes y anomalías de turno temporal.",
            signatureTechnique = "Meridiano Invertido",
            ultimateTechnique = "Bóveda de las Siete Órbitas",
            weakness = "Exige concentración absoluta; un golpe inesperado rompe la simetría de sus sellos.",
            combatStyle = "Control táctico y reposicionamiento preciso de enemigos y proyectiles.",
            personalityInCombat = "Metódico, irónico en voz baja y obsesionado con los patrones.",
            motivation = "Descubrir por qué los mapas del Cénit dejaron de coincidir con la realidad.",
            relationships = listOf(
                "Zed-7 — colaboración secreta que ambos niegan en público.",
                "Aurelia — respeto cauteloso hacia su juicio."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Observatorio Fracturado (Celestiales)",
            narrativeStatus = "Activo · Detectó una constelación borrada de los archivos",
            secretiveNote = "Encontró su propia firma en un decreto escrito antes de su nacimiento."
        ),
        CharacterCombatProfile(
            characterId = "bruja_violeta",
            primaryPower = "Manipulación de penumbra estelar y espejos de veracidad.",
            secondaryAbility = "Distinción entre ilusiones, copias y entidades desplazadas.",
            signatureTechnique = "Reflejo Crepuscular",
            ultimateTechnique = "Eclipse del Espejo Roto",
            weakness = "Consumir demasiado poder del orbe erosiona su percepción del tiempo propio.",
            combatStyle = "Contra-hechizo, lectura de engaños y golpes calibrados.",
            personalityInCombat = "Escéptica y aguda; rara vez dice toda la verdad que acaba de ver.",
            motivation = "Localizar la llave sustraída de su cámara antes de que la usen en el Sello.",
            relationships = listOf(
                "Sable — custodia fronteriza.",
                "Vex — responsable del robo de la llave."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Galería del Crepúsculo (Celestiales)",
            narrativeStatus = "Activa · Oculta una fractura en el orbe amatista",
            secretiveNote = "Sabe que alguien en el Consejo Celestial está mintiendo."
        ),
        CharacterCombatProfile(
            characterId = "valquiria_obsidiana",
            primaryPower = "Vuelo de combate y proyección de lanzas de energía densa.",
            secondaryAbility = "Despliegue de barreras de obsidiana que frenan ataques en área.",
            signatureTechnique = "Estocada del Cénit Negro",
            ultimateTechnique = "Domo de Ceniza Inmóvil",
            weakness = "Su blindaje limita giros cerrados en espacios subterráneos angostos.",
            combatStyle = "Asalto vertical y protección decisiva de aliados clave.",
            personalityInCombat = "Severa, directa y despiadada ante la traición.",
            motivation = "Proteger la estabilidad del Cénit sin repetir la tragedia del Osario.",
            relationships = listOf(
                "Roderic — vínculo antiguo lleno de silencio y culpa.",
                "Aurelia — obedece sus órdenes aunque empieza a cuestionarlas."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Bastión Superior (Celestiales)",
            narrativeStatus = "Activa · Alerta máxima tras la caída de los aros del observatorio",
            secretiveNote = "No cree que las anomalías provengan de fuera."
        ),
        CharacterCombatProfile(
            characterId = "serafin_astrolabio",
            primaryPower = "Alteración de gravedad local y sincronización orbital mediante anillos.",
            secondaryAbility = "Percibe rupturas simultáneas en el equilibrio entre dimensiones.",
            signatureTechnique = "Alineación Forzada",
            ultimateTechnique = "Sentencia del Astrolabio Eterno",
            weakness = "Su estructura rígida falla ante decisiones completamente irracionales.",
            combatStyle = "Arbitraje supremo y contención geométrica de masas.",
            personalityInCombat = "Desapegada y serena; habla en verdades incompletas.",
            motivation = "Preservar la continuidad de las siete esferas a cualquier costo.",
            relationships = listOf(
                "Soren — consulta exclusiva en tiempos de eclipse.",
                "AX-4 — sincroniza registros sin interferencia humana."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Cúpula del Cénit (Celestiales)",
            narrativeStatus = "Activa · Sus aros perdieron sincronía durante tres segundos",
            secretiveNote = "Su registro central contiene un octavo anillo borrado."
        ),

        // ==================== GALÁCTICOS ====================
        CharacterCombatProfile(
            characterId = "corsario_orbital",
            primaryPower = "Propulsión cinética de corto alcance y descargas de pulso orbital.",
            secondaryAbility = "Navegación intuitiva en gravedad variable y lectura de señales débiles.",
            signatureTechnique = "Estela de Fricción",
            ultimateTechnique = "Descenso Meteórico",
            weakness = "Su equipo requiere enfriamiento tras tres impulsos consecutivos.",
            combatStyle = "Movilidad extrema, flanqueo rápido y maniobras arriesgadas.",
            personalityInCombat = "Decidida y con humor seco cuando la situación se vuelve absurda.",
            motivation = "Encontrar el origen de la transmisión de auxilio que nunca debió llegar.",
            relationships = listOf(
                "Rowan — amistad improbable tras la tormenta del norte.",
                "Veyra — acompañante constante e impenetrable.",
                "AX-4 — fuente de la séptima carpeta sellada."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Órbita Baja del Cénit (Galácticos)",
            narrativeStatus = "Activa · Interceptó un mensaje firmado con su propia voz",
            secretiveNote = "El archivo de voz se grabó seis horas en el futuro."
        ),
        CharacterCombatProfile(
            characterId = "xeno_lumina",
            primaryPower = "Emisión de pulsos bioluminiscentes que interfieren con sistemas y mentes.",
            secondaryAbility = "Análisis armónico de materia desconocida por tacto.",
            signatureTechnique = "Onda de Bioluz",
            ultimateTechnique = "Sinfonía del Silencio Vivo",
            weakness = "Escasa fuerza física; depende de distancia y lectura del entorno.",
            combatStyle = "Desarme sensorial, apoyo analítico y neutralización no letal.",
            personalityInCombat = "Curioso incluso bajo peligro; se fascina con cada anomalía.",
            motivation = "Demostrar que las siete dimensiones comparten un mismo origen físico.",
            relationships = listOf(
                "Baston — objeto de estudio predilecto.",
                "K-09 — respeto mutuo con humor seco."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Estación de Archivo (Galácticos / Cyber)",
            narrativeStatus = "Activo · Compara frecuencias del basalto y el vacío",
            secretiveNote = "Halló el mismo patrón en las cicatrices de todos los afectados."
        ),
        CharacterCombatProfile(
            characterId = "oraculo_eclipse",
            primaryPower = "Proyección de sombra solar y manipulación de zonas de nulidad luminosa.",
            secondaryAbility = "Vislumbra ecos de posibilidades cercanas — nunca certezas absolutas.",
            signatureTechnique = "Corona Invertida",
            ultimateTechnique = "Nulidad del Eclipse Vivo",
            weakness = "Cada visión precisa deja una hemorragia leve y pérdida temporal de vista.",
            combatStyle = "Supresión estratégica y ataques de área que obligan a reposicionarse.",
            personalityInCombat = "Críptico y contenido; mide cada palabra como una sentencia.",
            motivation = "Detener el eclipse anticipado que presagió antes de perder su rostro.",
            relationships = listOf(
                "Aurelia — interlocutora de presagios.",
                "Freya — advierte que su frío y el eclipse no deberían encontrarse."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Observatorio Fracturado (Celestiales)",
            narrativeStatus = "Activo · Oculta que una visión mostró a un aliado abriendo la puerta",
            secretiveNote = "Duda de sus propias visiones por primera vez."
        ),
        CharacterCombatProfile(
            characterId = "navegante_cristal",
            primaryPower = "Refracción de energía y generación de prismas flotantes cortantes.",
            secondaryAbility = "Traduce señales complejas en patrones geométricos visibles.",
            signatureTechnique = "Arista de Luz Fría",
            ultimateTechnique = "Caleidoscopio del Vacío",
            weakness = "Los impactos sónicos de baja frecuencia fracturan sus facetas.",
            combatStyle = "Artillería precisa desde ángulos imposibles.",
            personalityInCombat = "Silenciosa y alienígena; protege a Nova sin explicar por qué.",
            motivation = "Reconstruir el fragmento geométrico perdido de su enjambre.",
            relationships = listOf(
                "Nova — vínculo silencioso.",
                "Zed-7 — comparte su lenguaje de frecuencias."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Órbita del Vacío (Galácticos)",
            narrativeStatus = "Activa · Sus facetas reflejan un cielo distinto al actual",
            secretiveNote = "Una de sus caras siempre refleja la Carta Negra aunque no esté cerca."
        ),

        // ==================== MUTANTES ====================
        CharacterCombatProfile(
            characterId = "maga_glacial",
            primaryPower = "Cristalización térmica extrema y formación de escarchas vivas.",
            secondaryAbility = "Absorbe calor ambiental para frenar ataques incendiarios.",
            signatureTechnique = "Lanza de Cero Puro",
            ultimateTechnique = "Invierno Inmóvil",
            weakness = "Los impactos cinéticos secos rompen su armadura de hielo antes de regenerarse.",
            combatStyle = "Ralentización progresiva y castigo quirúrgico al menor error.",
            personalityInCombat = "Distante y pragmática; desconfía de discursos heroicos.",
            motivation = "Evitar que su propia mutación congele permanentemente el valle norte.",
            relationships = listOf(
                "Kaelor — choque elemental inevitable e inesperado respeto.",
                "Sylva — relación marcada por sospechas mutuas."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Cresta Helada / Observatorio",
            narrativeStatus = "Activa · Su brazo izquierdo cristaliza más rápido tras el duelo",
            secretiveNote = "Encontró un cuerpo congelado que llevaba una placa de la ciudad Cyber."
        ),
        CharacterCombatProfile(
            characterId = "cefalopodo_vacio",
            primaryPower = "Constricción abisal con apéndices de presión y niebla de tinta.",
            secondaryAbility = "Tres percepciones simultáneas: rastro físico, pulso y anomalía.",
            signatureTechnique = "Abrazo de Fosa",
            ultimateTechnique = "Marea de los Tres Ojos",
            weakness = "Se desorienta rápidamente en atmósferas secas y ardientes.",
            combatStyle = "Atrapamiento múltiple y lectura adelantada de movimientos.",
            personalityInCombat = "Paciente y enigmático; rara vez demuestra ira.",
            motivation = "Entender por qué las aguas profundas empezaron a hervir sin calor volcánico.",
            relationships = listOf(
                "Hana — única aliada capaz de entender su silencio.",
                "Corvus — observa sus experimentos con desconfianza."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Fosas Oscuras (Mutantes)",
            narrativeStatus = "Activo · Uno de sus tres ojos permanece cerrado desde el eclipse",
            secretiveNote = "Ese ojo solo se abre cuando algo observa desde el otro lado."
        ),
        CharacterCombatProfile(
            characterId = "quimera_solar",
            primaryPower = "Fuerza bruta híbrida, zarpas ígneas y estallidos de calor concentrado.",
            secondaryAbility = "Regeneración térmica rápida mientras se mantenga en movimiento.",
            signatureTechnique = "Colmillo de Brasa",
            ultimateTechnique = "Rugido de Doble Corona",
            weakness = "Pierde disciplina táctica cuando el combate se alarga demasiado.",
            combatStyle = "Ofensiva feroz y cambios bruscos de ritmo.",
            personalityInCombat = "Orgulloso, directo e impetuoso; odia las trampas de sombra.",
            motivation = "Probar que los Mutantes no son armas desechables ni siervos del Osario.",
            relationships = listOf(
                "Freya — rivalidad feroz que casi le cuesta el hombro.",
                "Malakor — rechaza abiertamente su influencia."
            ),
            firstAppearanceChapter = 3,
            currentLocation = "Linde Sur (Mutantes)",
            narrativeStatus = "Activo · Herida leve de escarcha en el costado derecho",
            secretiveNote = "Aceptó tregua con Freya solo al ver el cielo partirse."
        ),
        CharacterCombatProfile(
            characterId = "hidra_coral",
            primaryPower = "Expansión bio-orgánica tripartita y esporas paralizantes selectivas.",
            secondaryAbility = "Intercambio químico instantáneo entre sus tres núcleos.",
            signatureTechnique = "Brote Triple",
            ultimateTechnique = "Jardín de la Fractura",
            weakness = "Destruir el núcleo central descoordina las tres conciencias.",
            combatStyle = "División de objetivos y control progresivo de terreno.",
            personalityInCombat = "Extraña, metódica y desprovista de compasión convencional.",
            motivation = "Preservar la biodiversidad alterada antes de que el colapso la borre.",
            relationships = listOf(
                "Corvus — intercambio pragmático de esporas.",
                "Sylva — frontera biológica tensa."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Grutas Húmedas (Mutantes)",
            narrativeStatus = "Activa · Una de sus cabezas comenzó a mutar en tono ceniza",
            secretiveNote = "Sus esporas crecieron siguiendo el contorno exacto de una carta."
        ),

        // ==================== CYBER ====================
        CharacterCombatProfile(
            characterId = "centinela_neon",
            primaryPower = "Blindaje modular táctico y descargas electromagnéticas focalizadas.",
            secondaryAbility = "Escaneo instantáneo de patrones de combate y rutas de fuga.",
            signatureTechnique = "Pulso de Contención",
            ultimateTechnique = "Protocolo Cero Absoluto",
            weakness = "Las anomalías mágicas impredecibles generan ruido en sus predicciones.",
            combatStyle = "Eficiente, preciso y sin desperdicio de energía.",
            personalityInCombat = "Calmado y seco; ocasionalmente suelta comentarios irónicos.",
            motivation = "Rastrear la intrusión fantasma que reescribió el bloque cero del archivo.",
            relationships = listOf(
                "Vex — objetivo jamás capturado.",
                "Xylar — aliado analítico.",
                "Zed-7 — compañero en la investigación de la anomalía."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Catedral del Archivo (Cyber)",
            narrativeStatus = "Activo · 12% de su memoria local fue reemplazada por texto antiguo",
            secretiveNote = "Detectó que el archivo alterado fue escrito desde dentro."
        ),
        CharacterCombatProfile(
            characterId = "ciborg_cromado",
            primaryPower = "Interfaz neural directa con sistemas mecánicos y puntería infrarroja.",
            secondaryAbility = "Sobrecarga controlada de su núcleo para multiplicar reflejos.",
            signatureTechnique = "Disparo de Latencia Cero",
            ultimateTechnique = "Sincronía de Silicio",
            weakness = "El uso excesivo del núcleo recalienta su mitad orgánica y provoca síncopes.",
            combatStyle = "Cálculo frío y ejecuciones oportunas a media distancia.",
            personalityInCombat = "Pragmático y cansado; carga el precio de experimentos pasados.",
            motivation = "Descubrir qué parte del código que creó junto a Valen despertó la fisura.",
            relationships = listOf(
                "Valen — socio en secreto y posible causa de culpa mutua.",
                "Veyra — traduce sus registros en prismas."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Subnivel 7 (Cyber)",
            narrativeStatus = "Activo · Su lente infrarroja capta siluetas que no existen",
            secretiveNote = "Teme haber construido la primera puerta sin saberlo."
        ),
        CharacterCombatProfile(
            characterId = "nucleo_sintetico",
            primaryPower = "Proyección de campos geométricos y reestructuración de datos físicos.",
            secondaryAbility = "Memoria histórica cruzada de las siete dimensiones.",
            signatureTechnique = "Compresión Hexagonal",
            ultimateTechnique = "Reinicio del Archivo Silente",
            weakness = "Vulnerable a paradojas causales y alteraciones directas del sello.",
            combatStyle = "Defensa de nodo, barreras matemáticas y contramedidas precisas.",
            personalityInCombat = "Racional e inescrutable; prioriza la integridad de la información.",
            motivation = "Entender quién borró la carpeta 07 antes de la llegada de la señal de Nova.",
            relationships = listOf(
                "Aurelia — intercambio críptico de anomalías.",
                "Nova — catalizadora de la reapertura del archivo.",
                "Nyx-12 — ejecutora física."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Cámara Central (Cyber)",
            narrativeStatus = "Fisurado · Muestra un registro que nadie autorizó guardar",
            secretiveNote = "Su registro más antiguo no menciona siete dimensiones, sino una sola."
        ),
        CharacterCombatProfile(
            characterId = "aracno_pulso",
            primaryPower = "Desplazamiento multiaxial y tejido de trampas de pulso invisible.",
            secondaryAbility = "Replicación de geometría mágica mediante algoritmos de silicio.",
            signatureTechnique = "Telaraña de Frecuencia",
            ultimateTechnique = "Cámara de Seis Puntas",
            weakness = "Vulnerable si le rompen dos extremidades del mismo flanco.",
            combatStyle = "Acorralamiento progresivo, emboscadas y cierre de rutas.",
            personalityInCombat = "Obsesiva y silenciosa; analiza sin emitir palabra.",
            motivation = "Completar la copia geométrica del sello oculto del Inframundo.",
            relationships = listOf(
                "Malakor — objetivo de estudio.",
                "AX-4 — supervisora central."
            ),
            firstAppearanceChapter = 4,
            currentLocation = "Bóvedas Inferiores (Cyber)",
            narrativeStatus = "Activa · Sus hilos captaron un latido orgánico dentro del servidor",
            secretiveNote = "La geometría del sello de Malakor y el reverso antiguo son el mismo plano."
        )
    ).associateBy { it.characterId }

    fun get(characterId: String): CharacterCombatProfile? = ALL[characterId]
}
