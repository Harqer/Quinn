import com.meta.wearable.dat.core.models.Device
fun main() {
    val clazz = Device::class.java
    clazz.declaredMethods.forEach { println("Method: ${it.name}") }
    clazz.declaredFields.forEach { println("Field: ${it.name}") }
}
