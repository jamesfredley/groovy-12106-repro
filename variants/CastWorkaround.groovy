package variants

import groovy.transform.CompileStatic

/**
 * CAST WORKAROUND - compiles on 5.0.7-SNAPSHOT for this minimal shape.
 *
 * Casting the subtype argument to the EXACT declared parameter type (`Object`) makes STC
 * resolve the inherited static correctly. This is the minimal-case workaround.
 *
 * IMPORTANT CAVEAT: in the full Apache Grails `grails-data-graphql-core` module this cast
 * is NOT sufficient - the real `Arguable` / `ComplexTyped` traits still fail to resolve the
 * inherited `ExecutesClosures.withDelegate` even with `(Object)` casts (the error there is
 * `Arguable#withDelegate(Closure, Object)` not found). The real module therefore still needs
 * the parent helper body inlined into each sub-trait. The cast only demonstrates that the
 * argument's static type is the relevant variable in the minimal case.
 */
@CompileStatic
trait ExecutesClosuresC {
    static void withDelegate(Closure closure, Object delegate) {
        if (closure != null) {
            closure.delegate = delegate
            closure.call()
        }
    }
}

final class SimpleArgumentC { }

@CompileStatic
trait ArguableC<T> extends ExecutesClosuresC {
    private void handle(SimpleArgumentC argument, Closure closure) {
        // OK: cast the subtype to the exact parameter type.
        withDelegate(closure, (Object) argument)
    }
}
