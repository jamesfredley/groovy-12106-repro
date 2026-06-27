package repro

import groovy.transform.CompileStatic

/**
 * MINIMAL REPRODUCER for GROOVY-12106
 * "STC cannot resolve inherited static trait method from sub-trait body"
 * https://issues.apache.org/jira/browse/GROOVY-12106
 *
 * Running `./gradlew compileGroovy` against Apache Groovy 5.0.7-SNAPSHOT FAILS with:
 *
 *   [Static type checking] - Cannot find matching method
 *   repro.Arguable$Trait$Helper#withDelegate(java.lang.Class, groovy.lang.Closure, repro.SimpleArgument).
 *
 * TRIGGER (minimised):
 *   - parent trait declares a public `static` helper
 *   - a child trait `extends` the parent trait, under @CompileStatic
 *   - the child calls the inherited static and passes an argument whose static type
 *     is a PROPER SUBTYPE of the declared parameter type (here SimpleArgument for Object)
 *
 * When every argument EXACTLY matches the declared parameter types the call resolves
 * fine (see ../variants/PassingBaseline.groovy) - which is why a naive minimal repro
 * that passes `Object` does not reproduce, and the issue was closed "Cannot Reproduce".
 *
 * STC misroutes the call to `<ChildTrait>$Trait$Helper#withDelegate(java.lang.Class, ...)`
 * (note the synthetic `java.lang.Class` $self first argument) instead of resolving the
 * inherited helper on `ExecutesClosures$Trait$Helper`.
 *
 * Real-world impact: Apache Grails GraphQL DSL helper traits
 * (grails-data-graphql/core/.../entity/dsl/helpers/{ExecutesClosures,Arguable,ComplexTyped}.groovy).
 * Grails currently works around this by inlining the parent helper body into each
 * sub-trait. See ../variants/ for the cast workaround and a faithful Grails-shaped case.
 */
final class SimpleArgument { }

@CompileStatic
trait ExecutesClosures {
    static void withDelegate(Closure closure, Object delegate) {
        if (closure != null) {
            closure.delegate = delegate
            closure.call()
        }
    }
}

@CompileStatic
trait Arguable<T> extends ExecutesClosures {
    private void handle(SimpleArgument argument, Closure closure) {
        // FAILS under STC: argument (SimpleArgument) is a subtype of the `Object` parameter.
        withDelegate(closure, argument)
    }
}
