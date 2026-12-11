# Game Design Document (GDD) - 8 Ball Pool
**Autor:** Frank Jamir Urbina Gonzalez

## 1. Concepto Central
> Un juego de visió y calculo, el billar, una bola tiene que chocar a otras con la intención de que entre en la tronera.

## 2. Bucle Principal y Mecánicas (Reglas del Sistema)
*Explica las reglas lógicas sin ambigüedades.*
* **Condición de victoria:** El jugar tiene que introducir todas las bolas correspondiente en las diferentes troneras.
* **Condición de derrota:** El jugador pierde si introduce la bola número ocho antes de tiempo. 
* **Controles:** Lo esencial es el ratón ua que se usara para la trayectoria de la bola blanca y tambien para la fuerza del tiro.
* **Física y Movimiento:** Las bolas se mueven libremente por la mesa (no por casillas) y en una vista desde arriba, por lo que no 
                           les afecta la gravedad. Las bolas se frenan poco a poco por el roce con el tapete hasta detenerse. 
                           Cuando chocan contra los bordes de la mesa, rebotan cambiando de dirección, y si chocan entre ellas, 
                           se empujan transfiriéndose la fuerza del impacto.

## 3. Entidades (Mapeo de Clases)
*Enumera los objetos físicos o lógicos que existen en el juego. Esto será vital para el diagrama de clases en Lenguaje Unificado de Modelado (UML).*
* **Entidad 1 Bola:** Guarda su posición en la mesa, su velocidad actual, su número (o si es la blanca) y si ya entró en una tronera. Puede moverse, frenarse, rebotar y chocar con otras bolas.
* **Entidad 2 Taco:** Guarda el ángulo en el que apunta y la fuerza que el jugador le aplica al mantener presionado el ratón. Puede rotar alrededor de la bola blanca y golpear la bola.
* **Entidad 3 (Mesa / Gestor del Juego):**  Guarda la puntuación, el turno del jugador actual, las posiciones de las troneras y la lista de bolas que quedan en juego. Controla si el jugador ganó, perdió o si el turno debe cambiar

## 4. Máquina de Estados (Flujo de Pantallas)
*¿Por qué fases pasa el programa desde que arranca hasta que se cierra?*
1. **Estado INICIO:**Se ve el título del juego "8 Ball Pool", un fondo decorativo con la mesa y un botón o mensaje de "Hacer clic para jugar" para empezar la partida.
2. **Estado JUGANDO:**La partida está activa. Se muestra la mesa con todas las bolas, el taco y la puntuación actual. El jugador puede apuntar, disparar y ver el movimiento de las bolas en tiempo real.
3. **Estado FIN DEL JUEGO (GAME OVER):** Se detiene la partida y muestra un mensaje indicando quién ganó o si perdiste por meter la bola 8 antes de tiempo. Incluye la puntuación final y un botón para "Reiniciar partida".

## 5. La Instrucción Inicial (Prompt para la Inteligencia Artificial)
*Redacta el párrafo de instrucciones exactas que le darás a la Inteligencia Artificial (IA) en el futuro para que empiece a programar este juego en Java Swing. Sé directo, técnico y utiliza verbos de acción.*
> "Quiero que desarrolles un prototipo funcional de un juego de billar en Java utilizando la biblioteca gráfica JavaFX y el motor de físicas JBox2D. El proyecto debe poder ejecutarse con JDK Amazon Corretto 21.

El objetivo es crear un juego de billar en vista cenital donde el jugador pueda golpear la bola blanca usando el ratón, con física simulada para las colisiones, la fricción y los rebotes de las bolas.

El código principal debe estar organizado en el paquete es.sanalberto.frank, y la clase principal de ejecución debe llamarse Main, es decir: es.sanalberto.frank.Main.

El juego debe incluir las siguientes características:

1. Mesa de billar
    - Debe mostrarse una mesa de billar con superficie, bandas y troneras.
    - Las bandas deben tener colisión para que las bolas reboten.
    - Las troneras deben detectar cuando una bola entra.

2. Bolas
    - Debe existir una bola blanca controlada por el jugador.
    - Deben existir 15 bolas numeradas del 1 al 15.
    - Cada bola debe tener física dinámica usando JBox2D.
    - Las bolas deben comportarse con colisiones, fricción y rebotes similares a los de un billar.

3. Troneras
    - La mesa debe tener troneras en las esquinas y en los laterales.
    - Si una bola entra en una tronera, debe ser eliminada del juego.
    - Si la bola blanca entra en una tronera, debe volver a aparecer sobre la mesa.

4. Control con ratón
    - El jugador debe poder apuntar moviendo el ratón.
    - Al pulsar el ratón, debe fijarse la dirección del golpe.
    - Al arrastrar el ratón hacia abajo, debe cargarse la potencia del tiro.
    - Al soltar el botón del ratón, la bola blanca debe recibir un impulso según la dirección y la potencia cargada.

5. Taco de billar
    - Debe mostrarse visualmente un taco de billar detrás de la bola blanca.
    - El taco debe separarse de la bola blanca a medida que se carga la potencia, simulando el movimiento de golpeo.

6. Línea de puntería
    - Debe mostrarse una línea de puntería desde la bola blanca indicando la dirección del golpe.
    - Esta línea debe aparecer aunque todavía no se haya realizado el golpe.
    - Si la línea de puntería intersecta otra bola, debe mostrarse una segunda línea indicando, de forma aproximada, la dirección hacia donde saldrá esa bola después del impacto.

7. Física
    - Se debe usar JBox2D para simular el movimiento de las bolas.
    - El mundo físico no debe tener gravedad, ya que el juego es una vista desde arriba.
    - Se deben aplicar impulsos, fricción lineal, amortiguación y restitución para simular el comportamiento de las bolas sobre el paño de la mesa.

8. Interfaz
    - El juego debe renderizarse usando JavaFX, preferentemente mediante un Canvas.
    - Se debe usar un bucle de actualización, por ejemplo con AnimationTimer, para actualizar la física y dibujar el juego.

9. Resultado esperado
    - Se espera obtener un prototipo jugable donde el usuario pueda apuntar, cargar potencia con el ratón, golpear la bola blanca y ver cómo las demás bolas se mueven, rebotan y pueden entrar en las troneras.