from pathlib import Path
import unittest

ROOT = Path(__file__).resolve().parents[1]
SOURCE = (ROOT / "app/src/main/java/com/nexo/community/MessagingRepository.kt").read_text()


class MessengerAttachmentDownloadContractTests(unittest.TestCase):
    def test_each_attempt_requests_a_fresh_signed_url(self):
        helper = SOURCE.split("private suspend fun downloadAttachmentWithRefresh(", 1)[1].split(
            "private suspend fun downloadAttachmentToTempFile(", 1
        )[0]
        self.assertIn("repeat(3)", helper)
        self.assertIn("getAttachmentSignedUrl(attachment)", helper)
        self.assertIn("currentCoroutineContext().ensureActive()", helper)

    def test_only_transient_http_and_io_errors_are_retried(self):
        helper = SOURCE.split("private suspend fun downloadAttachmentWithRefresh(", 1)[1].split(
            "private suspend fun downloadAttachmentToTempFile(", 1
        )[0]
        self.assertIn("error.statusCode in setOf(401, 403, 408, 429)", helper)
        self.assertIn("error.statusCode in 500..599", helper)
        self.assertIn("is java.io.IOException -> true", helper)
        self.assertIn("if (!retryable || attempt == 2) throw error", helper)

    def test_download_rejects_bad_sizes_and_cleans_partial_files(self):
        downloader = SOURCE.split("private suspend fun downloadAttachmentToTempFile(", 1)[1].split(
            "suspend fun forwardMessageContent(", 1
        )[0]
        self.assertIn("AttachmentDownloadHttpException(responseCode)", downloader)
        self.assertIn("total > 50L * 1024L * 1024L", downloader)
        self.assertIn("total != expectedSize", downloader)
        self.assertIn("temp.delete()", downloader)
        self.assertIn("connection?.disconnect()", downloader)

    def test_both_attachment_forward_paths_use_refreshing_downloader(self):
        self.assertGreaterEqual(SOURCE.count("downloadAttachmentWithRefresh(attachment)"), 2)
        self.assertNotIn("NexoCloudflareMediaClient.downloadSignedUrlToFile(signedUrl, tempFile)", SOURCE)


if __name__ == "__main__":
    unittest.main()
