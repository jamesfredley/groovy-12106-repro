package variants

import groovy.transform.CompileStatic

/**
 * PASSING BASELINE - this compiles fine on 5.0.7-SNAPSHOT.
 *
 * Identical structure to the failing repro, EXCEPT the argument passed to the inherited
 * static exactly matches the declared parameter type (`Object`), instead of a subtype.
 * This is why a naive minimal repro does not reproduce GROOVY-12106 and it was closed
 * "Cannot Reproduce": the bug only shows when an argument is a PROPER SUBTYPE.
 *
 * (Files under variants/ are NOT part of the Gradle source set; they are reference
 *  snippets. Compile manually if desired, e.g.:
 *    groovyc -cp groovy-5.0.7-SNAPSHOT.jar variants/PassingBaseline.groovy )
 */
@CompileStatic
trait ExecutesClosuresB {
    static void withDelegate(Closure closure, Object delegate) {
        if (closure != null) {
            closure.delegate = delegate
            closure.call()
        }
    }
}

@CompileStatic
trait ArguableB<T> extends ExecutesClosuresB {
    private void handle(Object argument, Closure closure) {
        // OK: argument is exactly Object (the declared parameter type).
        withDelegate(closure, argument)
    }
}
