export function putToPresignedUrl(
  url: string,
  file: File,
  contentType: string,
  onProgress: (ratio: number) => void
) {
  const xhr = new XMLHttpRequest()
  const promise = new Promise<void>((resolve, reject) => {
    xhr.open("PUT", url)
    xhr.setRequestHeader("Content-Type", contentType)
    xhr.upload.onprogress = (event) => {
      if (event.lengthComputable && event.total > 0) {
        onProgress(event.loaded / event.total)
      }
    }
    xhr.onload = () => {
      if (xhr.status >= 200 && xhr.status < 300) {
        resolve()
        return
      }
      reject(new Error("upload failed"))
    }
    xhr.onerror = () => {
      reject(new Error("upload failed"))
    }
    xhr.onabort = () => {
      reject(new DOMException("Aborted", "AbortError"))
    }
    xhr.send(file)
  })

  return {
    promise,
    abort: () => {
      xhr.abort()
    },
  }
}
