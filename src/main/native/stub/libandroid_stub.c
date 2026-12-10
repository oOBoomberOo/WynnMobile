/* Link-time stand-in for Android's libandroid.so. Never shipped or loaded. */
void *ASensorManager_getInstance(void) { return 0; }
void *ASensorManager_getDefaultSensor(void *m, int t) { return 0; }
void *ASensorManager_createEventQueue(void *m, void *l, int i, void *c, void *d) { return 0; }
int ASensorEventQueue_enableSensor(void *q, void *s) { return 0; }
int ASensorEventQueue_disableSensor(void *q, void *s) { return 0; }
int ASensorEventQueue_setEventRate(void *q, void *s, int u) { return 0; }
long ASensorEventQueue_getEvents(void *q, void *e, unsigned long c) { return 0; }
void *ALooper_prepare(int o) { return 0; }
int ASensor_getMinDelay(void *s) { return 0; }
