/* ARMv7-only diagnostic: no engine calls, dependencies or persistent changes.
 * Armbat logs the JNI_OnLoad return value if this guest code ran. */
__attribute__((visibility("default")))
int JNI_OnLoad(void *vm, void *reserved) {
    (void)vm;
    (void)reserved;
    return 0x00010006; /* JNI_VERSION_1_6 */
}
