package mylab;

public class lab0 {
    sealed interface Command {
        record Deposit(int amount) implements Command {}
        record Skip() implements Command {}
        record Withdraw(int amount) implements Command {}
    }

    static String describe(Command c) {
        return switch (c) {
            case Command.Deposit d when d.amount() <= 0 -> "podejrzana wpłata " + d.amount();
            case Command.Deposit d -> "wpłata " + d.amount();
            case Command.Skip s -> "pomijam";
            case Command.Withdraw w when w.amount() > 1000 -> "duża wypłata " + w.amount();
            case Command.Withdraw w -> "wypłata " + w.amount();
        };
    }

    public static void main(String[] args) {
        System.out.println(describe(new Command.Deposit(100)));
        System.out.println(describe(new Command.Deposit(-5)));
        System.out.println(describe(new Command.Skip()));
        System.out.println(describe(new Command.Withdraw(1005)));
        System.out.println(describe(new Command.Withdraw(120)));
    }
}
