package info.fadl.mamalauncher;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import org.junit.Test;

/** Apache-2.0 redistribution carries the license and NOTICE inside the APK.
 *  The packaged copies must stay identical to the repository root files. */
public class LegalAssetsTest {
    private static void assertSame(String root, String packaged) throws Exception {
        File source = new File("../" + root);
        File copy = new File("src/main/assets/legal/" + packaged);
        assertTrue("missing " + source, source.isFile());
        assertTrue("missing packaged copy " + copy, copy.isFile());
        assertArrayEquals(packaged + " in the APK drifted from the root " + root
                        + ": copy the root file to app/src/main/assets/legal/",
                Files.readAllBytes(source.toPath()), Files.readAllBytes(copy.toPath()));
    }

    @Test public void apkCarriesTheProjectLicense() throws Exception {
        assertSame("LICENSE", "LICENSE");
    }

    @Test public void apkCarriesTheNotices() throws Exception {
        assertSame("NOTICE.md", "NOTICE.md");
    }
}
