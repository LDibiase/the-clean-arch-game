# despues/

El mismo cierre de boletín con Clean Architecture: `domain`, `application` (con su puerto) y `adapters`, armados en
`UseCaseConfig`. Empezá por [`Boletin`](src/main/java/com/cleanarchgame/ejemplo/despues/domain/Boletin.java) y
[`CerrarBoletinUseCase`](src/main/java/com/cleanarchgame/ejemplo/despues/application/CerrarBoletinUseCase.java), y
mirá sus tests, que corren sin Spring. El recorrido del antes al después, paso a paso, está en
[`../README.md`](../README.md).
