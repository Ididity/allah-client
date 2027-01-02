package methodclient.ai;

import com.sun.jna.Memory;
import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;

/** Windows: bindet das Hilfsprogramm ans Spiel. Stürzt Minecraft ab, beendet Windows es sofort mit. */
interface Jobs extends StdCallLibrary {
   Pointer CreateJobObjectW(Pointer security, WString name);

   boolean SetInformationJobObject(Pointer job, int kind, Pointer info, int size);

   boolean AssignProcessToJobObject(Pointer job, Pointer process);

   Pointer OpenProcess(int access, boolean inherit, int pid);

   boolean CloseHandle(Pointer handle);

   static void tie(Process p) {
      if (Engine.WINDOWS && Native.POINTER_SIZE == 8) {
         try {
            Jobs k = Native.load("kernel32", Jobs.class);
            Pointer job = k.CreateJobObjectW(null, null);
            // JOBOBJECT_EXTENDED_LIMIT_INFORMATION mit KILL_ON_JOB_CLOSE. Der Griff bleibt offen, bis das Spiel endet
            Memory m = new Memory(144L);
            m.clear();
            m.setInt(16L, 0x2000);
            Pointer h = k.OpenProcess(0x0101, false, (int)p.pid());
            if (job != null && h != null && k.SetInformationJobObject(job, 9, m, 144)) {
               k.AssignProcessToJobObject(job, h);
            }

            if (h != null) {
               k.CloseHandle(h);
            }
         } catch (Throwable t) {
            // Dann beendet es das Spiel beim normalen Schließen, und den Rest räumt der nächste Start weg
         }
      }
   }
}
