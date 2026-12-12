package net.hybridyaksa.kumbau.virtualroot;

import android.os.Bundle;

/** Private IPC contract for Kumbau's userspace-only Virtual Root broker. */
interface IVirtualRootService {
    Bundle execute(in Bundle request);
}
