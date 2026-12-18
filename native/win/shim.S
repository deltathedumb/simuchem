# Windows x64 support linked into every Vitra DLL: setjmp/longjmp, stack probe, _fltused.
        .text
        .globl vitra_setjmp
vitra_setjmp:
        movq %rbx, 0(%rcx)
        movq %rbp, 8(%rcx)
        movq %rdi, 16(%rcx)
        movq %rsi, 24(%rcx)
        movq %r12, 32(%rcx)
        movq %r13, 40(%rcx)
        movq %r14, 48(%rcx)
        movq %r15, 56(%rcx)
        leaq 8(%rsp), %rdx
        movq %rdx, 64(%rcx)
        movq (%rsp), %rdx
        movq %rdx, 72(%rcx)
        movdqu %xmm6, 80(%rcx)
        movdqu %xmm7, 96(%rcx)
        movdqu %xmm8, 112(%rcx)
        movdqu %xmm9, 128(%rcx)
        movdqu %xmm10, 144(%rcx)
        movdqu %xmm11, 160(%rcx)
        movdqu %xmm12, 176(%rcx)
        movdqu %xmm13, 192(%rcx)
        movdqu %xmm14, 208(%rcx)
        movdqu %xmm15, 224(%rcx)
        stmxcsr 240(%rcx)
        fnstcw 244(%rcx)
        xorl %eax, %eax
        ret

        .globl vitra_longjmp
vitra_longjmp:
        movq 0(%rcx), %rbx
        movq 8(%rcx), %rbp
        movq 16(%rcx), %rdi
        movq 24(%rcx), %rsi
        movq 32(%rcx), %r12
        movq 40(%rcx), %r13
        movq 48(%rcx), %r14
        movq 56(%rcx), %r15
        movdqu 80(%rcx), %xmm6
        movdqu 96(%rcx), %xmm7
        movdqu 112(%rcx), %xmm8
        movdqu 128(%rcx), %xmm9
        movdqu 144(%rcx), %xmm10
        movdqu 160(%rcx), %xmm11
        movdqu 176(%rcx), %xmm12
        movdqu 192(%rcx), %xmm13
        movdqu 208(%rcx), %xmm14
        movdqu 224(%rcx), %xmm15
        ldmxcsr 240(%rcx)
        fldcw 244(%rcx)
        movl %edx, %eax
        testl %eax, %eax
        jnz 1f
        movl $1, %eax
1:      movq 64(%rcx), %rsp
        jmpq *72(%rcx)

# Stack probe: touches each 4 KiB page of a large frame. In: rax = size. Preserves all but r10/r11.
        .globl __chkstk
__chkstk:
        movq %rcx, %r10
        movq %rax, %r11
        leaq 8(%rsp), %rcx
        cmpq $0x1000, %r11
        jb 2f
3:      subq $0x1000, %rcx
        orq $0, (%rcx)
        subq $0x1000, %r11
        cmpq $0x1000, %r11
        ja 3b
2:      subq %r11, %rcx
        orq $0, (%rcx)
        movq %r10, %rcx
        ret

        .data
        .globl _fltused
_fltused:
        .long 0x9875
