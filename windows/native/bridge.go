// SPDX-License-Identifier: MIT
// Clienty You bridge to the upstream AmneziaWG Windows tunnel service.
package main

import "C"

import (
	"crypto/rand"
	"log"
	"unsafe"

	"github.com/amnezia-vpn/amneziawg-windows/v3/tunnel"
	"golang.org/x/crypto/curve25519"
	"golang.org/x/sys/windows"
)

//export WireGuardTunnelService
func WireGuardTunnelService(config *uint16, name *uint16) bool {
	tunnel.UseFixedGUIDInsteadOfDeterministic = true
	err := tunnel.RunConfig(windows.UTF16PtrToString(config), windows.UTF16PtrToString(name))
	if err != nil {
		log.Printf("Service run error: %v", err)
	}
	return err == nil
}

//export WireGuardGenerateKeypair
func WireGuardGenerateKeypair(publicKey *byte, privateKey *byte) {
	pub := (*[32]byte)(unsafe.Pointer(publicKey))
	priv := (*[32]byte)(unsafe.Pointer(privateKey))
	if _, err := rand.Read(priv[:]); err != nil {
		panic(err)
	}
	priv[0] &= 248
	priv[31] = (priv[31] & 127) | 64
	curve25519.ScalarBaseMult(pub, priv)
}

func main() {}
