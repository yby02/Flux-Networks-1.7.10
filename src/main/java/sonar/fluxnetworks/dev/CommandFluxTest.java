package sonar.fluxnetworks.dev;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentText;

/**
 * Dev only. {@code /fluxtest selftest <phase|all> [exit]} runs the server self test and writes
 * flux-test-report.txt next to the world; with "exit" the server stops afterwards.
 */
public class CommandFluxTest extends CommandBase {

    @Override
    public String getCommandName() {
        return "fluxtest";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/fluxtest selftest <" + String.join("|", DevSelfTest.PHASES) + "|all> [exit]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length >= 2 && args[0].equals("selftest")) {
            boolean exit = args.length >= 3 && args[2].equals("exit");
            String error = DevSelfTest.start(args[1], exit);
            sender.addChatMessage(new ChatComponentText(error == null ? "Flux self test " + args[1] + " started" : error));
            return;
        }
        throw new WrongUsageException(getCommandUsage(sender));
    }
}
