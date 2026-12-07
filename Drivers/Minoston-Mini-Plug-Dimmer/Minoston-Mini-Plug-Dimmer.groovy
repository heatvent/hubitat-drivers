/**
 *  IMPORT URL: https://raw.githubusercontent.com/heatvent/hubitat-drivers/main/Drivers/Minoston-Mini-Plug-Dimmer/Minoston-Mini-Plug-Dimmer.groovy
 *
 *  Minoston Mini Plug Dimmer (MP21ZD / MP21D)
 *
 *  A small driver for the Minoston Z-Wave Plus 800 mini plug-in dimmer. It does what Hubitat's built-in
 *  "Minoston Mini Plug Dimmer" driver does (on/off, level, level change, min/max dim and the report
 *  interval parameters, S2) with one difference: full brightness (device level 99) is reported as 100%.
 *  The preference names match the built-in driver (configParam11/12/13), so switching drivers keeps
 *  the saved settings.
 *
 *  Author:    Heatvent
 *  Namespace: Heatvent
 *
 *  ---------------------------------------------------------------------------------------------------
 *  1.0.0 (2026-12-06) - Initial release. Device level 99 is reported as 100%.
 */

import groovy.transform.Field

@Field static final String DRIVER_VERSION = "1.0.0"

@Field static final Map commandClassVersions = [
    0x20: 1,   // Basic
    0x26: 2,   // Switch Multilevel
    0x6C: 1,   // Supervision
    0x70: 1,   // Configuration
    0x72: 2,   // Manufacturer Specific
    0x86: 2    // Version
]

@Field static final Map MIN_DIM_OPTIONS = ["0": "Disabled", "1": "1%", "2": "2%", "3": "3%", "4": "4%", "5": "5%",
    "6": "6%", "7": "7%", "8": "8%", "9": "9%", "10": "10%", "15": "15%", "20": "20%", "25": "25%", "30": "30%",
    "35": "35%", "40": "40%", "45": "45%", "50": "50%"]
@Field static final Map MAX_DIM_OPTIONS = ["0": "Disabled", "50": "50%", "55": "55%", "60": "60%", "65": "65%",
    "70": "70%", "75": "75%", "80": "80%", "85": "85%", "90": "90%", "91": "91%", "92": "92%", "93": "93%",
    "94": "94%", "95": "95%", "96": "96%", "97": "97%", "98": "98%", "99": "99%"]
@Field static final Map REPORT_OPTIONS = ["1": "1 Minute", "5": "5 Minutes", "10": "10 Minutes", "15": "15 Minutes",
    "20": "20 Minutes", "25": "25 Minutes", "30": "30 Minutes", "35": "35 Minutes", "40": "40 Minutes",
    "45": "45 Minutes", "50": "50 Minutes", "55": "55 Minutes", "60": "1 Hour"]

metadata {
    definition(name: "Minoston Mini Plug Dimmer (100%)", namespace: "Heatvent", author: "Heatvent",
               importUrl: "https://raw.githubusercontent.com/heatvent/hubitat-drivers/main/Drivers/Minoston-Mini-Plug-Dimmer/Minoston-Mini-Plug-Dimmer.groovy") {
        capability "Actuator"
        capability "Switch"
        capability "SwitchLevel"
        capability "ChangeLevel"
        capability "Light"
        capability "Refresh"
        capability "Configuration"

        fingerprint mfr: "0312", prod: "FF00", deviceId: "FF0D", inClusters: "0x5E,0x9F,0x55,0x87,0x7A,0x5A,0x70,0x8E,0x59,0x85,0x86,0x6C,0x73,0x26,0x72", deviceJoinName: "Minoston Mini Plug Dimmer"
    }
    preferences {
        input name: "configParam11", type: "enum", title: "Minimum Dim", options: MIN_DIM_OPTIONS, defaultValue: "10"
        input name: "configParam12", type: "enum", title: "Maximum Dim", options: MAX_DIM_OPTIONS, defaultValue: "99"
        input name: "configParam13", type: "enum", title: "Temperature Report Interval", options: REPORT_OPTIONS, defaultValue: "1"
        input name: "logEnable", type: "bool", title: "Enable debug logging", defaultValue: false
        input name: "txtEnable", type: "bool", title: "Enable descriptionText logging", defaultValue: true
    }
}

// ---------------------------------------------------------------------------------------------------
// Lifecycle
// ---------------------------------------------------------------------------------------------------
void installed() {
    updateDataValue("driverVersion", DRIVER_VERSION)
    runIn(2, "refresh")
}

List<String> updated() {
    updateDataValue("driverVersion", DRIVER_VERSION)
    if (logEnable) runIn(1800, "logsOff")
    return configure()
}

List<String> configure() {
    updateDataValue("driverVersion", DRIVER_VERSION)
    List<String> cmds = []
    [11, 12, 13].each { Integer num ->
        def value = settings["configParam${num}"]
        if (value != null && value != "") {
            cmds << secure(zwave.configurationV1.configurationSet(parameterNumber: num, size: 1, scaledConfigurationValue: value as Integer))
            cmds << secure(zwave.configurationV1.configurationGet(parameterNumber: num))
        }
    }
    cmds << secure(zwave.switchMultilevelV2.switchMultilevelGet())
    return delayBetween(cmds, 300)
}

void logsOff() {
    log.warn "${device.displayName}: debug logging disabled"
    device.updateSetting("logEnable", [value: "false", type: "bool"])
}

// ---------------------------------------------------------------------------------------------------
// Commands
// ---------------------------------------------------------------------------------------------------
List<String> on() {
    if (logEnable) log.debug "${device.displayName}: on()"
    state.digital = true
    return delayBetween([
        secure(zwave.switchMultilevelV2.switchMultilevelSet(value: 0xFF, dimmingDuration: 0)),
        secure(zwave.switchMultilevelV2.switchMultilevelGet())
    ], 2500)
}

List<String> off() {
    if (logEnable) log.debug "${device.displayName}: off()"
    state.digital = true
    return delayBetween([
        secure(zwave.switchMultilevelV2.switchMultilevelSet(value: 0x00, dimmingDuration: 0)),
        secure(zwave.switchMultilevelV2.switchMultilevelGet())
    ], 2500)
}

List<String> setLevel(level) {
    return setLevel(level, 0)
}

List<String> setLevel(level, duration) {
    if (logEnable) log.debug "${device.displayName}: setLevel(${level}, ${duration})"
    Integer value = Math.max(Math.min((level ?: 0) as Integer, 99), 0)   // Z-Wave levels are 0-99
    Integer secs = Math.max(Math.min((duration ?: 0) as Integer, 7620), 0)
    Integer dur = secs > 127 ? Math.min(127 + (Math.round(secs / 60.0d) as Integer), 254) : secs
    state.digital = true
    return delayBetween([
        secure(zwave.switchMultilevelV2.switchMultilevelSet(value: value, dimmingDuration: dur)),
        secure(zwave.switchMultilevelV2.switchMultilevelGet())
    ], (secs * 1000 + 2500) as Integer)
}

String startLevelChange(direction) {
    if (logEnable) log.debug "${device.displayName}: startLevelChange(${direction})"
    Integer upDown = direction == "down" ? 1 : 0
    return secure(zwave.switchMultilevelV2.switchMultilevelStartLevelChange(upDown: upDown, ignoreStartLevel: 1, startLevel: 0, dimmingDuration: 3))
}

List<String> stopLevelChange() {
    if (logEnable) log.debug "${device.displayName}: stopLevelChange()"
    state.digital = true
    return delayBetween([
        secure(zwave.switchMultilevelV2.switchMultilevelStopLevelChange()),
        secure(zwave.switchMultilevelV2.switchMultilevelGet())
    ], 300)
}

List<String> refresh() {
    if (logEnable) log.debug "${device.displayName}: refresh()"
    return [secure(zwave.switchMultilevelV2.switchMultilevelGet())]
}

// ---------------------------------------------------------------------------------------------------
// Parsing
// ---------------------------------------------------------------------------------------------------
void parse(String description) {
    def cmd = zwave.parse(description, commandClassVersions)
    if (cmd) {
        zwaveEvent(cmd)
    } else if (logEnable) {
        log.debug "${device.displayName}: could not parse ${description}"
    }
}

void zwaveEvent(hubitat.zwave.commands.supervisionv1.SupervisionGet cmd) {
    def encap = cmd.encapsulatedCommand(commandClassVersions)
    if (encap) zwaveEvent(encap)
    sendHubCommand(new hubitat.device.HubAction(
        secure(zwave.supervisionV1.supervisionReport(sessionID: cmd.sessionID, reserved: 0, moreStatusUpdates: false, status: 0xFF)),
        hubitat.device.Protocol.ZWAVE))
}

void zwaveEvent(hubitat.zwave.commands.switchmultilevelv2.SwitchMultilevelReport cmd) {
    if (logEnable) log.debug "${device.displayName}: ${cmd}"
    levelEvent(cmd.value as Integer)
}

void zwaveEvent(hubitat.zwave.commands.basicv1.BasicReport cmd) {
    if (logEnable) log.debug "${device.displayName}: ${cmd}"
    levelEvent(cmd.value as Integer)
}

void zwaveEvent(hubitat.zwave.commands.basicv1.BasicSet cmd) {
    if (logEnable) log.debug "${device.displayName}: ${cmd}"
    levelEvent(cmd.value as Integer)
}

void zwaveEvent(hubitat.zwave.commands.configurationv1.ConfigurationReport cmd) {
    if (logEnable) log.debug "${device.displayName}: parameter ${cmd.parameterNumber} = ${cmd.scaledConfigurationValue}"
}

void zwaveEvent(hubitat.zwave.commands.versionv2.VersionReport cmd) {
    String fw = "${cmd.firmware0Version}.${cmd.firmware0SubVersion}"
    if (logEnable) log.debug "${device.displayName}: firmware ${fw}"
    updateDataValue("firmwareVersion", fw)
}

void zwaveEvent(hubitat.zwave.Command cmd) {
    if (logEnable) log.debug "${device.displayName}: unhandled ${cmd}"
}

private void levelEvent(Integer raw) {
    String type = state.digital ? "digital" : "physical"
    state.remove("digital")
    if (raw == null) return
    if (raw == 0) {
        if (device.currentValue("switch") != "off" && txtEnable) log.info "${device.displayName} was turned off [${type}]"
        sendEvent(name: "switch", value: "off", descriptionText: "${device.displayName} was turned off", type: type)
        return
    }
    // 99 (and 0xFF, "on at last level") is full brightness on the Z-Wave 0-99 scale: report it as 100%
    Integer pct = raw >= 99 ? 100 : raw
    if (device.currentValue("switch") != "on" && txtEnable) log.info "${device.displayName} was turned on [${type}]"
    sendEvent(name: "switch", value: "on", descriptionText: "${device.displayName} was turned on", type: type)
    if (device.currentValue("level") as Integer != pct && txtEnable) log.info "${device.displayName} is ${pct}%"
    sendEvent(name: "level", value: pct, unit: "%", descriptionText: "${device.displayName} is ${pct}%", type: type)
}

private String secure(hubitat.zwave.Command cmd) {
    return zwaveSecureEncap(cmd.format())
}
