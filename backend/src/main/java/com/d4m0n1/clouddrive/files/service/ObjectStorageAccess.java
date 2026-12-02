package com.d4m0n1.clouddrive.files.service;

import com.d4m0n1.clouddrive.common.storage.ObjectStorage;
import com.d4m0n1.clouddrive.common.web.ApiException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class ObjectStorageAccess {

    private final ObjectProvider<ObjectStorage> storage;

    public ObjectStorageAccess(ObjectProvider<ObjectStorage> storage) {
        this.storage = storage;
    }

    public ObjectStorage require() {
        ObjectStorage objectStorage = storage.getIfAvailable();
        if (objectStorage == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Object storage is not configured");
        }
        return objectStorage;
    }
}
