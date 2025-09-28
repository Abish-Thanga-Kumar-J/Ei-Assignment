import java.time.LocalTime;
import java.util.*;
import java.util.function.Predicate;

interface SmartDevice {
    int getId();
    String getType();
    void executeCommand(String command);
    String getStatus();
}

abstract class BaseDevice implements SmartDevice {
    protected int id;
    protected boolean powered = false;

    public BaseDevice(int id) {
        this.id = id;
    }

    public int getId() { return id; }
    public void setPower(boolean state) { this.powered = state; }
    public boolean isPowered() { return powered; }
}

class Light extends BaseDevice {
    public Light(int id) { super(id); }

    public String getType() { return "light"; }

    public void executeCommand(String command) {
        if ("turnOn".equals(command)) setPower(true);
        else if ("turnOff".equals(command)) setPower(false);
    }

    public String getStatus() {
        return "Light " + id + " is " + (powered ? "On" : "Off");
    }
}

class Thermostat extends BaseDevice {
    private int temperature = 70;

    public Thermostat(int id) { super(id); }

    public String getType() { return "thermostat"; }

    public void executeCommand(String command) {
        if (command.startsWith("setTemp:")) {
            this.temperature = Integer.parseInt(command.split(":")[1]);
        } else if ("turnOn".equals(command)) setPower(true);
        else if ("turnOff".equals(command)) setPower(false);
    }

    public int getTemperature() { return temperature; }

    public String getStatus() {
        return "Thermostat " + id + " is set to " + temperature + " degrees";
    }
}

class DoorLock extends BaseDevice {
    public DoorLock(int id) { super(id); }

    public String getType() { return "door"; }

    public void executeCommand(String command) {
        if ("lock".equals(command)) setPower(false);
        else if ("unlock".equals(command)) setPower(true);
    }

    public String getStatus() {
        return "Door " + id + " is " + (powered ? "Unlocked" : "Locked");
    }
}

abstract class DeviceFactory {
    abstract SmartDevice createDevice(int id);
}

class LightFactory extends DeviceFactory {
    SmartDevice createDevice(int id) { return new Light(id); }
}

class ThermostatFactory extends DeviceFactory {
    SmartDevice createDevice(int id) { return new Thermostat(id); }
}

class DoorLockFactory extends DeviceFactory {
    SmartDevice createDevice(int id) { return new DoorLock(id); }
}

class DeviceFactoryProducer {
    public static DeviceFactory getFactory(String type) {
        return switch (type.toLowerCase()) {
            case "light" -> new LightFactory();
            case "thermostat" -> new ThermostatFactory();
            case "door" -> new DoorLockFactory();
            default -> throw new IllegalArgumentException("Unknown device type: " + type);
        };
    }
}

class DeviceProxy implements SmartDevice {
    private SmartDevice realDevice;
    private boolean accessAllowed = true;

    public DeviceProxy(SmartDevice device) {
        this.realDevice = device;
    }

    public void setAccess(boolean allowed) {
        this.accessAllowed = allowed;
    }

    public int getId() { return realDevice.getId(); }
    public String getType() { return realDevice.getType(); }

    public void executeCommand(String command) {
        if (!accessAllowed) {
            return;
        }
        realDevice.executeCommand(command);
    }

    public String getStatus() {
        if (!accessAllowed) return "[ACCESS DENIED]";
        return realDevice.getStatus();
    }
}

interface SystemObserver {
    void onEvent(Map<String, Object> eventData);
}

class AutomationManager implements SystemObserver {
    private List<Trigger> triggers = new ArrayList<>();

    public void addTrigger(Trigger trigger) {
        triggers.add(trigger);
    }

    public void onEvent(Map<String, Object> eventData) {
        for (Trigger t : triggers) {
            t.evaluate(eventData);
        }
    }
}

class Trigger {
    private Predicate<Map<String, Object>> condition;
    private Runnable action;

    public Trigger(Predicate<Map<String, Object>> condition, Runnable action) {
        this.condition = condition;
        this.action = action;
    }

    public void evaluate(Map<String, Object> eventData) {
        if (condition.test(eventData)) {
            action.run();
        }
    }
}

class ScheduledTask {
    LocalTime time;
    String command;
    int deviceId;

    public ScheduledTask(LocalTime time, String command, int deviceId) {
        this.time = time;
        this.command = command;
        this.deviceId = deviceId;
    }

    public boolean shouldExecute(LocalTime now) {
        return now.equals(time);
    }

    public String getCommand() { return command; }
    public int getDeviceId() { return deviceId; }

    @Override
    public String toString() {
        return "{device: " + deviceId + ", time: \"" + time + "\", command: \"" + command + "\"}";
    }
}

class SmartHomeHub {
    private Map<Integer, DeviceProxy> devices = new HashMap<>();
    private List<ScheduledTask> scheduledTasks = new ArrayList<>();
    private AutomationManager automationManager = new AutomationManager();
    private LocalTime currentTime = LocalTime.of(12, 0);

    public void addDevice(String type, int id) {
        DeviceFactory factory = DeviceFactoryProducer.getFactory(type);
        SmartDevice device = factory.createDevice(id);
        devices.put(id, new DeviceProxy(device));
    }

    public void removeDevice(int id) {
        devices.remove(id);
    }

    public void turnOn(int id) {
        getDevice(id).executeCommand("turnOn");
    }

    public void turnOff(int id) {
        getDevice(id).executeCommand("turnOff");
    }

    public void lockDoor(int id) {
        getDevice(id).executeCommand("lock");
    }

    public void unlockDoor(int id) {
        getDevice(id).executeCommand("unlock");
    }

    public void setThermostatTemp(int id, int temp) {
        getDevice(id).executeCommand("setTemp:" + temp);
    }

    public void setSchedule(int deviceId, String timeStr, String command) {
        LocalTime time = LocalTime.parse(timeStr);
        scheduledTasks.add(new ScheduledTask(time, command, deviceId));
    }

    public void addTrigger(String key, String operator, Object value, String actionCommand) {
        Predicate<Map<String, Object>> condition = buildCondition(key, operator, value);
        Runnable action = () -> executeAction(actionCommand);
        automationManager.addTrigger(new Trigger(condition, action));
    }

    private Predicate<Map<String, Object>> buildCondition(String key, String op, Object value) {
        return data -> {
            if (!data.containsKey(key)) return false;
            Object actual = data.get(key);

            if (actual instanceof Integer ai && value instanceof Integer vi) {
                return switch (op) {
                    case ">" -> ai > vi;
                    case "<" -> ai < vi;
                    case ">=" -> ai >= vi;
                    case "<=" -> ai <= vi;
                    case "==" -> ai.equals(vi);
                    default -> false;
                };
            }
            return false;
        };
    }

    private void executeAction(String command) {
        if (command.startsWith("turnOff(")) {
            int id = Integer.parseInt(command.substring(8, command.length()-1));
            turnOff(id);
        } else if (command.startsWith("turnOn(")) {
            int id = Integer.parseInt(command.substring(7, command.length()-1));
            turnOn(id);
        }
    }

    private DeviceProxy getDevice(int id) {
        return devices.get(id);
    }

    public void simulateTick() {
        currentTime = currentTime.plusMinutes(1);

        for (ScheduledTask task : scheduledTasks) {
            if (task.shouldExecute(currentTime)) {
                getDevice(task.getDeviceId()).executeCommand(task.getCommand());
            }
        }

        Map<String, Object> systemState = new HashMap<>();
        for (DeviceProxy proxy : devices.values()) {
            SmartDevice dev = getRealDevice(proxy);
            if (dev instanceof Thermostat t) {
                systemState.put("temperature", t.getTemperature());
                break;
            }
        }
        automationManager.onEvent(systemState);
    }

    private SmartDevice getRealDevice(DeviceProxy proxy) {
        try {
            java.lang.reflect.Field field = DeviceProxy.class.getDeclaredField("realDevice");
            field.setAccessible(true);
            return (SmartDevice) field.get(proxy);
        } catch (Exception e) {
            return null;
        }
    }

    public String getStatusReport() {
        StringBuilder sb = new StringBuilder();
        for (DeviceProxy proxy : devices.values()) {
            sb.append(proxy.getStatus()).append(". ");
        }
        return sb.toString().trim();
    }

    public String getScheduledTasks() {
        return scheduledTasks.toString();
    }

    public String getAutomatedTriggers() {
        return "[Triggers Active: " + automationManager.triggers.size() + "]";
    }

    public void setCurrentTime(LocalTime time) {
        this.currentTime = time;
    }
}

public class SmartHomeDemo {
    public static void main(String[] args) {
        SmartHomeHub hub = new SmartHomeHub();

        hub.addDevice("light", 1);
        hub.addDevice("thermostat", 2);
        hub.addDevice("door", 3);

        hub.turnOn(1);
        hub.setSchedule(2, "06:00", "turnOn");
        hub.addTrigger("temperature", ">", 75, "turnOff(1)");

        hub.setThermostatTemp(2, 76);
        hub.simulateTick();

        System.out.println("Status Report: " + hub.getStatusReport());
        System.out.println("Scheduled Tasks: " + hub.getScheduledTasks());
        System.out.println("Automated Triggers: " + hub.getAutomatedTriggers());
    }
}