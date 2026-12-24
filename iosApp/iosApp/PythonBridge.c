#include "PythonBridge.h"

#include <Python/Python.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>

typedef struct {
    StatusCallback call;
    void *context;
} Callback;

static PyObject *report_status(PyObject *self, PyObject *text) {
    Callback *callback = PyCapsule_GetPointer(self, NULL);
    const char *status = PyUnicode_AsUTF8(text);
    if (!callback || !status) return NULL;
    callback->call(status, callback->context);
    Py_RETURN_NONE;
}

static PyMethodDef status_method = {"status", report_status, METH_O, NULL};

/// Starts Python once, with the standard library from <resources>/python and vidsave.py from <resources>/app.
static int start(const char *resources) {
    if (Py_IsInitialized()) return 1;
    PyPreConfig text;
    PyPreConfig_InitIsolatedConfig(&text);
    text.utf8_mode = 1; // so video titles can be file names in any language
    PyStatus status = Py_PreInitialize(&text);

    char path[4096];
    PyConfig config;
    PyConfig_InitIsolatedConfig(&config);
    config.write_bytecode = 0;
    config.install_signal_handlers = 0;
    snprintf(path, sizeof path, "%s/python", resources);
    if (!PyStatus_Exception(status)) status = PyConfig_SetBytesString(&config, &config.home, path);
    if (!PyStatus_Exception(status)) status = Py_InitializeFromConfig(&config);
    PyConfig_Clear(&config);
    if (PyStatus_Exception(status)) {
        fprintf(stderr, "Python didn't start: %s\n", status.err_msg ? status.err_msg : "unknown");
        return 0;
    }
    snprintf(path, sizeof path, "%s/app", resources);
    PyObject *folder = PyUnicode_DecodeFSDefault(path);
    if (folder) PyList_Insert(PySys_GetObject("path"), 0, folder);
    Py_XDECREF(folder);
    PyEval_SaveThread(); // let later calls come from any thread
    return 1;
}

char *python_download(const char *resources, const char *storage, const char *link,
                      const char *folder, StatusCallback on_status, void *context) {
    static pthread_mutex_t starting = PTHREAD_MUTEX_INITIALIZER;
    pthread_mutex_lock(&starting);
    int started = start(resources);
    pthread_mutex_unlock(&starting);
    if (!started) return strdup("The downloader couldn't start.");

    PyGILState_STATE gil = PyGILState_Ensure();
    Callback callback = {on_status, context};
    char *answer = NULL;
    PyObject *capsule = PyCapsule_New(&callback, NULL, NULL);
    PyObject *status = capsule ? PyCFunction_New(&status_method, capsule) : NULL;
    PyObject *module = status ? PyImport_ImportModule("vidsave") : NULL;
    PyObject *result = module ? PyObject_CallMethod(module, "download", "sssO", link, folder, storage, status) : NULL;
    const char *text = result ? PyUnicode_AsUTF8(result) : NULL;
    if (text) answer = strdup(text);
    if (PyErr_Occurred()) PyErr_Print();
    Py_XDECREF(result);
    Py_XDECREF(module);
    Py_XDECREF(status);
    Py_XDECREF(capsule);
    PyGILState_Release(gil);
    return answer ? answer : strdup("The downloader stopped unexpectedly.");
}
