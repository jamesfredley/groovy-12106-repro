# GROOVY-12106 reproducer - sub-trait cannot resolve an inherited super-trait `static` under `@CompileStatic`

Standalone, pure-Groovy reproducer for
[GROOVY-12106](https://issues.apache.org/jira/browse/GROOVY-12106)
*"STC cannot resolve inherited static trait method from sub-trait body"*,
verified against **Apache Groovy `5.0.7-SNAPSHOT`** (the current `GROOVY_5_0_X` tip).

The issue was closed **Resolved / Cannot Reproduce**, but it **still reproduces** - the
minimal repro that was tried almost certainly passed arguments whose static type *exactly*
matched the parameter type. The bug only appears when an argument is a **proper subtype** of
the declared parameter type.

## Reproduce

```bash
./gradlew compileGroovy
```

Fails with:

```
startup failed:
.../repro/TraitStaticStcBug.groovy: [Static type checking] - Cannot find matching method
repro.Arguable$Trait$Helper#withDelegate(java.lang.Class, groovy.lang.Closure, repro.SimpleArgument).
Please check if the declared type is correct and if the method exists.
       withDelegate(closure, argument)
       ^
```

Note the receiver: STC misroutes the call to **`Arguable$Trait$Helper`** (the *child* trait's
helper) with a synthetic **`java.lang.Class`** `$self` first argument, instead of resolving the
inherited helper on `ExecutesClosures$Trait$Helper`.

## The trigger (minimised)

All of these together:

1. A parent trait declares a `public static` helper, e.g. `static void withDelegate(Closure, Object)`.
2. A child trait `extends` the parent trait, under `@CompileStatic`.
3. The child's body calls the inherited static and passes an argument whose **static type is a
   proper subtype** of the declared parameter type (here `SimpleArgument` for the `Object` param).

If every argument **exactly** matches the declared parameter types, the call resolves fine -
see [`variants/PassingBaseline.groovy`](variants/PassingBaseline.groovy). That exact-type case
is why the issue reads "Cannot Reproduce".

`@DelegatesTo` on the closure parameter, a stateful trait field, and the presence of an
implementing class are **not** required - they were ruled out by bisection. The single
necessary ingredient beyond the trait-extends-trait + `@CompileStatic` shape is the
**subtype argument**.

## Files

| File | Purpose | `compileGroovy` |
|---|---|---|
| [`src/main/groovy/repro/TraitStaticStcBug.groovy`](src/main/groovy/repro/TraitStaticStcBug.groovy) | Minimal failing case (subtype argument) | **FAILS** |
| [`variants/PassingBaseline.groovy`](variants/PassingBaseline.groovy) | Same shape, exact-type (`Object`) argument | compiles |
| [`variants/CastWorkaround.groovy`](variants/CastWorkaround.groovy) | Cast the subtype to the exact param type | compiles (minimal case only) |

`variants/` files are reference snippets and are **not** part of the Gradle source set (so the
default build fails on exactly one file - the minimal repro).

## Real-world impact (Apache Grails)

The pattern comes straight from the Grails GraphQL DSL helper traits in
[`apache/grails-core`](https://github.com/apache/grails-core/pull/15557):

- `grails-data-graphql/core/src/main/groovy/org/grails/gorm/graphql/entity/dsl/helpers/ExecutesClosures.groovy` - `static void withDelegate(@DelegatesTo(...) Closure, Object)`
- `.../helpers/Arguable.groovy` - `trait Arguable<T> extends ExecutesClosures`, calls `withDelegate(closure, customArgument)` where `CustomArgument` is a subtype of `Object`
- `.../helpers/ComplexTyped.groovy` - same, with `Field`

In the **full** `grails-data-graphql-core` module the `(Object)` cast shown in
[`variants/CastWorkaround.groovy`](variants/CastWorkaround.groovy) is **not** sufficient - the
real traits still fail to resolve the inherited static even with the cast (error there:
`Arguable#withDelegate(Closure, Object)` not found), so Grails currently has to **inline** the
parent helper body into each sub-trait. A proper STC fix in Groovy would let Grails delete that
duplication.

## Call forms tried (every workaround that resolves a sub-trait -> parent-trait static)

Every alternative to inlining was tested both standalone (this repo's shapes) and in the
**full** `grails-data-graphql-core` module. None is usable in the real module:

| Call form (in the child trait body) | Minimal standalone | Full Grails module |
|---|---|---|
| `Parent.withDelegate(closure, arg)` (qualified) | FAIL `java.lang.Class#withDelegate` | FAIL |
| `withDelegate(closure, arg)` (unqualified, subtype arg) | FAIL `Child$Trait$Helper#withDelegate(Class, ...)` | FAIL |
| `withDelegate(closure, (Object) arg)` (cast to exact param type) | compiles | FAIL `Child#withDelegate(Closure, Object)` |
| `this.withDelegate(closure, arg)` (subtype arg) | FAIL `Child$Trait$Helper#withDelegate(Class, ...)` | FAIL |
| `Parent.super.withDelegate(closure, arg)` | compiles | **`BUG! ... unexpected NullPointerException` in phase 'semantic analysis'** (compiler crash) |
| `@groovy.transform.Virtual` on the static + any of the above | no change | no change |
| Inline the helper body in each child trait | n/a | **works** (current Grails workaround) |

Two things stand out for the Groovy team:

1. Call forms that compile in a minimal repro (`(Object)` cast, `Parent.super.m()`) do **not**
   compile in the real module, so a minimal "it works for me" check is misleading - the bug's
   surface is wider than the minimal repro.
2. `Parent.super.withDelegate(...)` **crashes the compiler** with a `NullPointerException` during
   semantic analysis in the real module, which is a separate defect worth fixing regardless.

## History / context

- `@Anchored` (GROOVY-12093) made this resolve, but it was voted down by the Groovy PMC and
  removed, replaced by `@groovy.transform.Virtual`.
- `@Virtual` only restores *per-implementer override* dispatch for **same-trait** /
  **implementing-class** calls; it does not make a child trait resolve an inherited
  **parent-trait** static (verified - adding `@Virtual` does not change the failure above).

## Environment

- Apache Groovy `5.0.7-SNAPSHOT` (Apache snapshots repo)
- JDK 21
- Gradle wrapper pinned in this project
