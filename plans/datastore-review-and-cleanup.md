# Generic Datastore review and cleanup

## Scope and constraints

Review `generic-datastore-core`, `generic-datastore-preferences`, `generic-datastore-proto` and
`generic-datastore-compose`. Keep Core independent of UI and storage implementations. Preferences
and Proto depend on Core; Compose uses Core's delegated preferences and the Preferences batch API.
Keep implementation and test changes within those four modules. Seek approval for any further
repository changes beyond this requested plan.

Preserve public signatures, default arguments, JVM facades, published inline helpers, API snapshots,
preference keys, serialization formats, backup representations and Proto schemas. Preserve the
documented differences in read failure handling: Preferences falls back on transient I/O errors
and propagates corruption; Proto surfaces both as corruption. Keep cancellation observable.
Preserve nullable removal, non-null reset, field-only Proto reset and in-memory isolation.

## Execution order

1. **Establish a baseline.** Inspect the Gradle conventions, CI tasks, dependencies, tests and API
   dumps. Run the four modules' JVM suites and compilation, formatting and compatibility checks.
   Record existing failures separately. Check the available Android and iOS environments.
2. **Reproduce issues.** Add focused `commonTest` cases using the existing platform fixtures and
   Compose runtime harness. Keep blocking tests separate. Run regressions before implementing
   fixes, preserving existing assertions.
3. **Core.** Check dispatcher inheritance, parent/child cancellation and initial values under
   different `SharingStarted` policies. Preserve the platform filesystem boundary. Retain existing
   contracts and dependencies unless evidence supports a change.
4. **Preferences.** Test mixed JSON array elements, cancellation, mutable snapshot isolation,
   batch exclusions, atomic updates and declaration order. Reuse snapshot accessors for equivalent
   single-key operations. Consolidate factory initialization and duplicate batch construction.
   Review set encoding, positional destructuring and backup filtering for avoidable allocations.
   Preserve storage-specific handle equality, missing-key behavior and valid serialized nulls.
5. **Proto.** Test failed path production for leaked child jobs. Consolidate factory paths and
   clean up failed initialization while retaining migration, corruption and backup wiring. Review
   whole-object delegation, custom list and set conversion, and redundant internal wrappers.
   Verify field updates preserve sibling fields and that serializer failures leave data intact.
6. **Compose.** Test stale optimistic values, repeated writes with equal values, cancellation,
   external changes, collector restarts, projection captures and disposal. Keep state reads free
   of snapshot writes, reconcile completed writes, and preserve immediate input feedback.
   Share equivalent batch and single-preference behavior. Delegate local overloads to receiver
   overloads. Preserve lifecycle-aware Android collection and the stable batch declaration contract.
7. **Review and validate.** After each change, run focused tests and check affected consumers.
   Verify indirect uses before deleting code or dependencies. Keep synchronization and dispatcher
   boundaries unless tests justify removal. Avoid dependency upgrades and speculative optimizations.

## Validation and reporting

Run module-scoped `compileKotlinJvm`, `compileTestKotlinJvm`, `jvmTest`, `compileAndroidMain`,
`compileAndroidDeviceTest`, `compileKotlinIosArm64`, `iosSimulatorArm64Test`, `spotlessCheck`,
`checkKotlinAbi` and available lint/static analysis tasks. Run `connectedAndroidDeviceTest` when
a device is available. Check the final diff, including new files, and ensure ABI dumps stay intact.

Report changes and tests per module, verified bug causes and fixes, cleanup, affected files and
line counts, compatibility results, baseline differences and remaining risks. Distinguish measured
results from source-level improvements. Document any skipped or blocked checks.
