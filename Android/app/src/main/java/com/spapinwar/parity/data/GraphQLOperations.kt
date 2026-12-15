package com.spapinwar.parity.data

/** GraphQL documents, verbatim from the iOS app (Parity/Parity/GraphQLOperations.swift). */
object GraphQLOperations {
    val healthCheck: String = """
        query HealthCheck {
          info {
            os {
              platform
            }
          }
        }
    """.trimIndent()

    val dashboard: String = """
        query GetDashboardData {
          info {
            time
            os {
              platform
              distro
              release
              uptime
              hostname
              kernel
            }
            cpu {
              manufacturer
              brand
              cores
              threads
              speed
              flags
            }
            baseboard {
              manufacturer
              model
              version
              memMax
              memSlots
            }
            devices {
              network {
                iface
                model
                vendor
                mac
                virtual
                speed
                dhcp
              }
            }
            versions {
              core {
                unraid
                api
                kernel
              }
            }
          }
          metrics {
            cpu {
              percentTotal
              cpus {
                percentTotal
                percentUser
                percentSystem
                percentIdle
              }
            }
            memory {
              total
              used
              free
              available
              percentTotal
            }
          }
          array {
            state
            capacity {
              kilobytes {
                total
                used
                free
              }
              disks {
                total
                used
                free
              }
            }
            disks {
              name
              size
              status
              temp
              device
              fsType
              type
              fsSize
              fsFree
              fsUsed
            }
            caches {
              name
              size
              status
              temp
              device
              fsType
              type
              fsSize
              fsFree
              fsUsed
            }
            boot {
              name
              device
              size
              fsSize
              fsFree
              fsUsed
              fsType
            }
          }
          docker {
            containers(skipCache: false) {
              id
              names
              image
              state
              status
              autoStart
              ports {
                privatePort
                publicPort
                type
              }
              created
            }
          }
          shares {
            name
            size
            used
            free
            comment
          }
          vars {
            name
            version
          }
          registration {
            type
            state
          }
        }
    """.trimIndent()

    val dockerContainers: String = """
        query GetDockerContainers {
          docker {
            containers(skipCache: false) {
              id
              names
              image
              state
              status
              autoStart
              ports {
                privatePort
                publicPort
                type
              }
              created
            }
          }
        }
    """.trimIndent()

    val vms: String = """
        query GetVMs {
          vms {
            domain {
              id
              name
              state
            }
          }
        }
    """.trimIndent()

    val notifications: String = """
        query GetNotifications(${'$'}filter: NotificationFilter!) {
          notifications {
            overview {
              unread {
                info
                warning
                alert
                total
              }
              archive {
                info
                warning
                alert
                total
              }
            }
            list(filter: ${'$'}filter) {
              id
              title
              subject
              description
              importance
              type
              link
              timestamp
              formattedTimestamp
            }
          }
        }
    """.trimIndent()

    val startArray: String = """
        mutation StartArray {
          array {
            setState(input: { desiredState: START }) {
              state
            }
          }
        }
    """.trimIndent()

    val stopArray: String = """
        mutation StopArray {
          array {
            setState(input: { desiredState: STOP }) {
              state
            }
          }
        }
    """.trimIndent()

    val startContainer: String = """
        mutation StartContainer(${'$'}id: PrefixedID!) {
          docker {
            start(id: ${'$'}id) {
              id
              state
              status
            }
          }
        }
    """.trimIndent()

    val stopContainer: String = """
        mutation StopContainer(${'$'}id: PrefixedID!) {
          docker {
            stop(id: ${'$'}id) {
              id
              state
              status
            }
          }
        }
    """.trimIndent()

    val startVM: String = """
        mutation StartVM(${'$'}id: PrefixedID!) {
          vm {
            start(id: ${'$'}id)
          }
        }
    """.trimIndent()

    val stopVM: String = """
        mutation StopVM(${'$'}id: PrefixedID!) {
          vm {
            stop(id: ${'$'}id)
          }
        }
    """.trimIndent()
}
